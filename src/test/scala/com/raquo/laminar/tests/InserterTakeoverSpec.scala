package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.{CollectionCommand, Inserter}
import com.raquo.laminar.utils.UnitSpec

import scala.collection.mutable

/** Switching an inserter slot (an `onMountInsert` context, or a `children <--` list item) from one
  * inserter to another must REMOVE and UNMOUNT the previous inserter's content — recursively for
  * nested dynamic items — not merely detach it (issue #157 follow-up).
  *
  * The takeover clears the old content through `InsertContext.replaceContent` ->
  * `removeContentMapNodesFromDom`, calling `Inserter.removeFromDynamicList` on every entry still in
  * the context's `contentMap`. If those entries are themselves DYNAMIC inserters (a nested
  * `child <--` / `children <--`), that routes to `DynamicInserter.removeFromDynamicList`, which
  * tears down the item's `NestedGroup` (owner + sentinels) recursively. `children.command <--`
  * tracks its content in the same `contentMap` (bracketed by a trailing sentinel), so the same
  * map-based teardown finds and unmounts it, and `setNextInserterType` then drops or reuses the
  * trailing sentinel depending on whether the new inserter type needs one.
  *
  * These tests assert the DOM result AND — wherever nodes carry mount/unmount callbacks — that the
  * removed nodes are actually UNMOUNTED by Laminar, not merely detached. The first group covers
  * `children <--` takeovers; the rest cover the full `children.command <--` type-switch matrix.
  */
class InserterTakeoverSpec extends UnitSpec {

  // -- `onMountInsert` context: takeover happens across an unmount / remount. The nested
  //    group lives on the parent element's lifecycle, so it re-mounts on remount and is then
  //    torn down by the takeover, leaving it net-unmounted (mounts == unmounts, mounts >= 2). --

  it("onMountInsert: `children <--` (with a nested `child <--` item) -> `child <--` unmounts the list's content") {
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val innerBus = new EventBus[String]
    val takeoverBus = new EventBus[String]

    // The list's single item is itself a dynamic inserter, so it lands in the outer
    // context's contentMap as a DynamicInserter (with a NestedGroup), not a plain node.
    val nestedChildItem: Inserter = child <-- innerBus.events.map(trackedDiv)
    var dynamicInserter: Inserter = children <-- Var[List[Inserter]](List(nestedChildItem)).signal
    val takeoverInserter: Inserter = child <-- takeoverBus.events.map(trackedDiv)

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)
    innerBus.writer.onNext("n1")

    // onMountInsert's sentinel, then the list's leading sentinel, the nested item's leading +
    // trailing sentinels bracketing n1, then the list's trailing sentinel.
    expectNode(div of ("Hello ", sentinel, sentinel, sentinel, div of "n1", sentinel, sentinel, " world"))
    assert(mounts("n1") == 1 && unmounts("n1") == 0)

    unmount()
    dynamicInserter = takeoverInserter
    mount(el)
    // The takeover teardown runs when `child <--` first emits (nothing to clear before then).
    takeoverBus.writer.onNext("k1")

    // The whole nested list (item's sentinels + n1) is gone; only the takeover child remains.
    expectNode(div of ("Hello ", sentinel, sentinel, div of "k1", " world"))
    assert(mounts("k1") == 1)
    // n1 rode the element's unmount / remount, then the takeover unmounted it: net-unmounted.
    assert(mounts("n1") == unmounts("n1"))
    assert(mounts("n1") >= 2)
  }

  it("onMountInsert: `children <--` (with a nested `children <--` item) -> `text <--` unmounts the list's content recursively") {
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val innerBus = new EventBus[List[Node]]
    val textBus = new EventBus[String]

    // Nested `children <--`: taking this down recurses (outer removeFromDynamicList ->
    // NestedGroup.removeFromParent -> nested removeContentMapNodesFromDom over g1 / g2).
    val nestedChildrenItem: Inserter = children <-- innerBus.events
    var dynamicInserter: Inserter = children <-- Var[List[Inserter]](List(nestedChildrenItem)).signal
    val takeoverInserter: Inserter = text <-- textBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)
    innerBus.writer.onNext(List(trackedDiv("g1"), trackedDiv("g2")))

    expectNode(div of ("Hello ", sentinel, sentinel, sentinel, div of "g1", div of "g2", sentinel, sentinel, " world"))
    assert(mounts("g1") == 1 && mounts("g2") == 1)

    unmount()
    dynamicInserter = takeoverInserter
    mount(el)
    textBus.writer.onNext("hi")

    expectNode(div of ("Hello ", sentinel, sentinel, "hi", " world"))
    assert(mounts("g1") == unmounts("g1") && mounts("g1") >= 2)
    assert(mounts("g2") == unmounts("g2") && mounts("g2") >= 2)
  }

  // -- A takeover doesn't blindly tear down the whole span: if `child <--` takes over a
  //    `children <--` and emits a node that's ALREADY in that span, only the OTHER items unmount.
  //    The surviving node is retained in place – neither unmounted nor re-mounted – as its
  //    ownership passes from the list to the `child <--`. This is the counterpart to the teardown
  //    tests above, and pins the `replaceContent(newItem = ...)` branch of `switchToChild`.
  //    The same holds when the surviving node is nested inside one of the list's dynamic items,
  //    at any depth: the nested item is torn down around it. --

  it("onMountInsert: `children <--` (a, b) -> `child <-- b` keeps b mounted, unmounts only a") {
    val tracker = createEventTracker()
    val childrenBus = new EventBus[List[Node]]
    val childBus = new EventBus[Div]

    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()

    var dynamicInserter: Inserter = children <-- childrenBus.events
    val takeoverInserter: Inserter = child <-- childBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")

    withClue("initial: children <-- renders a, b:") {
      mount(el)
      childrenBus.emit(List(a, b))
      expectNode(div of ("Hello ", sentinel, sentinel, div of "a", div of "b", sentinel, " world"))
      tracker
        .assertEvents(
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("unmount then remount rides a and b on the element's own lifecycle:") {
      unmount()
      dynamicInserter = takeoverInserter
      mount(el)
      // #Note: parent unmount / remount goes in the order the items joined their owner (a, b).
      tracker
        .assertEvents(
          _.unmounted("a"),
          _.unmounted("b"),
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("`child <-- b` takes over: b (already present) stays put, only a is torn down:") {
      childBus.emit(b)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "b", " world"))
      // The whole point: b is RETAINED, not re-mounted – its ownership just moves from the list to
      // the `child <--`. Only the other item (a) unmounts; there is no `mount:b` here.
      tracker.assertEvents(
        _.unmounted("a")
      )
    }
  }

  it("onMountInsert: `children <--` (a, nested `child <-- b`) -> `child <-- b` keeps b mounted, unmounts only a") {
    // Same as the test above, except that the list renders b through a nested `child <--` item.
    // Nesting must not change the outcome: b is already in the context's span, so the takeover
    // retains it rather than tearing down the nested item and then re-inserting b.
    val tracker = createEventTracker()
    val childrenBus = new EventBus[List[Inserter]]
    val childBus = new EventBus[Div]

    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()

    var dynamicInserter: Inserter = children <-- childrenBus.events
    val takeoverInserter: Inserter = child <-- childBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")

    withClue("initial: children <-- renders a, and b through a nested `child <--`:") {
      mount(el)
      childrenBus.emit(List(a, child <-- Val(b)))
      expectNode(div of ("Hello ", sentinel, sentinel, div of "a", sentinel, div of "b", sentinel, sentinel, " world"))
      tracker
        .assertEvents(
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("unmount then remount rides a and b on the element's own lifecycle:") {
      unmount()
      dynamicInserter = takeoverInserter
      mount(el)
      tracker
        .assertEvents(
          _.unmounted("a"),
          _.unmounted("b"),
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("`child <-- b` takes over: b (already present) stays put, only a is torn down:") {
      childBus.emit(b)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "b", " world"))
      // As in the un-nested test above: b is RETAINED, not re-mounted, so there's no `mount:b`.
      tracker.assertEvents(
        _.unmounted("a")
      )
    }
  }

  it("onMountInsert: `children <--` (a, nested `children <--` (c, nested `child <-- b`)) -> `child <-- b` keeps b mounted at depth 2") {
    val tracker = createEventTracker()
    val childrenBus = new EventBus[List[Inserter]]
    val childBus = new EventBus[Div]

    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    tracker.clear()

    var dynamicInserter: Inserter = children <-- childrenBus.events
    val takeoverInserter: Inserter = child <-- childBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")

    withClue("initial: b sits two levels deep, next to c:") {
      mount(el)
      childrenBus.emit(List(a, children <-- Val(List[Inserter](c, child <-- Val(b)))))
      expectNode(
        div.of(
          "Hello ",
          sentinel, // onMountInsert
          sentinel, // outer list
          div of "a",
          sentinel, // nested list
          div of "c",
          sentinel, div of "b", sentinel, // nested child
          sentinel, // nested list trailing
          sentinel, // outer list trailing
          " world"
        )
      )
      tracker
        .assertEvents(
          _.mounted("a"),
          _.mounted("c"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("unmount then remount rides everything on the element's own lifecycle:") {
      unmount()
      dynamicInserter = takeoverInserter
      mount(el)
      tracker
        .assertEvents(
          _.unmounted("a"),
          _.unmounted("c"),
          _.unmounted("b"),
          _.mounted("a"),
          _.mounted("c"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("`child <-- b` takes over: both nested items are torn down around b, which stays mounted:") {
      childBus.emit(b)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "b", " world"))
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("c")
      )
    }
  }

  it("onMountInsert: after `child <-- b` takes b over from a nested `child <--`, that nested inserter is dead") {
    // The retained node's previous owner (the nested `child <--`) is torn down, so its source
    // must no longer be able to touch the DOM – b now belongs to the takeover `child <--` alone.
    val tracker = createEventTracker()
    val childBus = new EventBus[Div]

    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    val d = tracker.createDiv("d")
    tracker.clear()

    val nestedVar = Var(b)
    var dynamicInserter: Inserter = children <-- Val(List[Inserter](a, child <-- nestedVar.signal))
    val takeoverInserter: Inserter = child <-- childBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")

    withClue("initial:") {
      mount(el)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "a", sentinel, div of "b", sentinel, sentinel, " world"))
      tracker
        .assertEvents(
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("remount with the takeover inserter, which then emits b:") {
      unmount()
      dynamicInserter = takeoverInserter
      mount(el)
      tracker
        .assertEvents(
          _.unmounted("a"),
          _.unmounted("b"),
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
      childBus.emit(b)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "b", " world"))
      tracker
        .assertEvents(
          _.unmounted("a")
        )
        .clear()
    }

    withClue("the old nested `child <--` no longer renders anything:") {
      nestedVar.set(c)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "b", " world"))
      tracker.assertNoEvents.clear()
    }

    withClue("the takeover `child <--` keeps working normally:") {
      childBus.emit(d)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "d", " world"))
      tracker
        .assertEvents(
          _.unmounted("b"),
          _.mounted("d")
        )
        .clear()
    }
  }

  it("onMountInsert: `children <--` (a, nested `child <-- b`) -> `child <-- x` unmounts a and b before mounting x") {
    // The counterpart of the tests above: a nested node that the takeover does NOT emit is torn
    // down as usual, and the old content unmounts before the new child mounts.
    val tracker = createEventTracker()
    val childrenBus = new EventBus[List[Inserter]]
    val childBus = new EventBus[Div]

    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val x = tracker.createDiv("x")
    tracker.clear()

    var dynamicInserter: Inserter = children <-- childrenBus.events
    val takeoverInserter: Inserter = child <-- childBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")

    withClue("initial:") {
      mount(el)
      childrenBus.emit(List(a, child <-- Val(b)))
      expectNode(div of ("Hello ", sentinel, sentinel, div of "a", sentinel, div of "b", sentinel, sentinel, " world"))
      tracker
        .assertEvents(
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
    }

    withClue("remount with the takeover inserter, which then emits x:") {
      unmount()
      dynamicInserter = takeoverInserter
      mount(el)
      tracker
        .assertEvents(
          _.unmounted("a"),
          _.unmounted("b"),
          _.mounted("a"),
          _.mounted("b")
        )
        .clear()
      childBus.emit(x)
      expectNode(div of ("Hello ", sentinel, sentinel, div of "x", " world"))
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b"),
        _.mounted("x")
      )
    }
  }

  it("onMountInsert: `children <--` (nested `child <-- b`, a) -> another `children <--` (a, b) keeps b mounted") {
    // A `children <--` takeover reconciles against the previous list's content, so it gets the
    // same treatment as a regular `children <--` update: b is released from the nested item
    // that's leaving, instead of being re-mounted.
    val tracker = createEventTracker()
    val takeoverBus = new EventBus[List[Node]]

    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()

    var dynamicInserter: Inserter = children <-- Val(List[Inserter](child <-- Val(b), a))
    val takeoverInserter: Inserter = children <-- takeoverBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")

    withClue("initial:") {
      mount(el)
      expectNode(div of ("Hello ", sentinel, sentinel, sentinel, div of "b", sentinel, div of "a", sentinel, " world"))
      tracker
        .assertEvents(
          _.mounted("b"),
          _.mounted("a")
        )
        .clear()
    }

    withClue("remount with the takeover inserter, which then emits (a, b):") {
      unmount()
      dynamicInserter = takeoverInserter
      mount(el)
      tracker
        .assertEvents(
          _.unmounted("b"),
          _.unmounted("a"),
          _.mounted("b"),
          _.mounted("a")
        )
        .clear()
      takeoverBus.emit(List(a, b))
      expectNode(div of ("Hello ", sentinel, sentinel, div of "a", div of "b", sentinel, " world"))
      tracker.assertNoEvents
    }
  }

  // -- `children <--` context: the parent stays mounted throughout, so unmount callbacks
  //    fire exactly when content is torn down – an unambiguous check. --

  it("children <--: removing a `children.command` item unmounts its whole span") {
    val lifecycle = mutable.Buffer[String]()
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => lifecycle += s"mount:$id"),
      onUnmountCallback(_ => lifecycle += s"unmount:$id")
    )

    val cmdBus = new EventBus[CollectionCommand[Node]]
    val commandItem: Inserter = children.command <-- cmdBus.events
    val itemsVar = Var[List[Inserter]](List(commandItem))

    mount(div("Hello", children <-- itemsVar.signal))

    // outer children<-- leading sentinel, then the command item's leading + trailing sentinels,
    // then the outer children<-- trailing sentinel.
    expectNode(div.of("Hello", sentinel, sentinel, sentinel, sentinel))

    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c1")))
    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c2")))

    assert(lifecycle.toList == List("mount:c1", "mount:c2"))
    expectNode(div.of("Hello", sentinel, sentinel, div of "c1", div of "c2", sentinel, sentinel))

    lifecycle.clear()

    // Remove the command item: its content AND all its sentinels are gone, c1/c2 unmount.
    itemsVar.set(Nil)

    assert(lifecycle.toList == List("unmount:c1", "unmount:c2"))
    expectNode(div.of("Hello", sentinel, sentinel))
  }

  it("children <--: switching a slot from `children.command` to `child <--` unmounts the command content") {
    val lifecycle = mutable.Buffer[String]()
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => lifecycle += s"mount:$id"),
      onUnmountCallback(_ => lifecycle += s"unmount:$id")
    )

    val cmdBus = new EventBus[CollectionCommand[Node]]
    val childBus = new EventBus[String]
    val commandItem: Inserter = children.command <-- cmdBus.events
    val childItem: Inserter = child <-- childBus.events.map(trackedDiv)

    val itemsVar = Var[List[Inserter]](List(commandItem))
    mount(div("Hello", children <-- itemsVar.signal))

    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c1")))
    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c2")))
    assert(lifecycle.toList == List("mount:c1", "mount:c2"))
    lifecycle.clear()

    // Replace the command item with a `child <--` item, then let the child emit.
    itemsVar.set(List(childItem))
    childBus.writer.onNext("k1")

    assert(lifecycle.toSet == Set("unmount:c1", "unmount:c2", "mount:k1"))
    expectNode(div.of("Hello", sentinel, sentinel, div of "k1", sentinel, sentinel))
  }

  // -- `onMountInsert` context: takeover happens across an unmount / remount. The old
  //    command nodes remount on the remount, then the takeover unmounts them again, so a
  //    correct teardown leaves them net-unmounted (mounts == unmounts, with mounts >= 2). --

  it("onMountInsert: `children.command` -> `child <--` unmounts the command's nodes") {
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val cmdBus = new EventBus[CollectionCommand[Node]]
    val xChildIx = new EventBus[Int]

    var dynamicInserter: Inserter = children.command <-- cmdBus.events
    val xChildInserter: Inserter = child <-- xChildIx.events.map(n => span("x" + n))

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)

    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c1")))
    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c2")))
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", div of "c2", sentinel, " world"))

    unmount()
    dynamicInserter = xChildInserter
    mount(el)
    xChildIx.emit(1)

    expectNode(div of ("Hello ", sentinel, sentinel, span of "x1", " world"))
    assert(mounts("c1") == unmounts("c1"))
    assert(mounts("c2") == unmounts("c2"))
    assert(mounts("c1") >= 2) // remount happened, so the final unmount is the takeover's
    assert(mounts("c2") >= 2)
  }

  it("onMountInsert: `children.command` -> `children <--` unmounts the command's nodes") {
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val cmdBus = new EventBus[CollectionCommand[Node]]
    val childrenBus = new EventBus[List[Node]]

    var dynamicInserter: Inserter = children.command <-- cmdBus.events
    val childrenInserter: Inserter = children <-- childrenBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)

    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c1")))
    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c2")))
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", div of "c2", sentinel, " world"))

    unmount()
    dynamicInserter = childrenInserter
    mount(el)
    childrenBus.writer.onNext(List(span("a"), span("b")))

    expectNode(div of ("Hello ", sentinel, sentinel, span of "a", span of "b", sentinel, " world"))
    assert(mounts("c1") == unmounts("c1"))
    assert(mounts("c2") == unmounts("c2"))
    assert(mounts("c1") >= 2)
  }

  it("onMountInsert: `children.command` -> `text <--` unmounts the command's nodes") {
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val cmdBus = new EventBus[CollectionCommand[Node]]
    val textBus = new EventBus[String]

    var dynamicInserter: Inserter = children.command <-- cmdBus.events
    val textInserter: Inserter = text <-- textBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)

    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c1")))
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", sentinel, " world"))

    unmount()
    dynamicInserter = textInserter
    mount(el)
    textBus.writer.onNext("hi")

    expectNode(div of ("Hello ", sentinel, sentinel, "hi", " world"))
    assert(mounts("c1") == unmounts("c1"))
    assert(mounts("c1") >= 2)
  }

  // -- The reverse direction: `children.command` taking over another inserter's content.
  //    (That content IS in extraNodesMap, so it was already handled – these guard it.) --

  it("onMountInsert: `child <--` -> `children.command` removes and unmounts the previous child") {
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val childBus = new EventBus[String]
    val cmdBus = new EventBus[CollectionCommand[Node]]

    var dynamicInserter: Inserter = child <-- childBus.events.map(trackedDiv)
    val commandInserter: Inserter = children.command <-- cmdBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)
    childBus.writer.onNext("p1")
    expectNode(div of ("Hello ", sentinel, sentinel, div of "p1", " world"))

    unmount()
    dynamicInserter = commandInserter
    mount(el)
    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c1")))

    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", sentinel, " world"))
    // The previous child must be gone from the DOM and net-unmounted.
    assert(mounts("p1") == unmounts("p1"))
  }

  it("onMountInsert: `children <--` -> `children.command` removes and unmounts the previous children") {
    // Distinct from the `child <--` case above: `children <--` is a MULTI-node span that
    // already owns a trailing sentinel. So the takeover exercises `replaceContent`
    // tearing down several tracked nodes at once, and `setNextInserterType` REUSING the existing
    // trailing sentinel (both inserter types need one) rather than inserting a fresh one.
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val childrenBus = new EventBus[List[Node]]
    val cmdBus = new EventBus[CollectionCommand[Node]]

    var dynamicInserter: Inserter = children <-- childrenBus.events
    val commandInserter: Inserter = children.command <-- cmdBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)
    childrenBus.writer.onNext(List(trackedDiv("p1"), trackedDiv("p2")))
    expectNode(div of ("Hello ", sentinel, sentinel, div of "p1", div of "p2", sentinel, " world"))

    unmount()
    dynamicInserter = commandInserter
    mount(el)
    cmdBus.writer.onNext(CollectionCommand.Append(trackedDiv("c1")))

    // Both previous children are gone; the (reused) trailing sentinel still brackets the span,
    // and the command's Append lands right before it.
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", sentinel, " world"))
    assert(mounts("p1") == unmounts("p1"))
    assert(mounts("p2") == unmounts("p2"))
  }

  it("onMountInsert: `text <--` -> `children.command` removes the previous text node") {
    // Mirrors the `child <--` case (both are `ChildType` – a single node, no trailing sentinel),
    // completing the reverse matrix against the forward `command -> {child, children, text}` tests.
    // A `text <--` node has no mount/unmount callbacks, so we assert the DOM result only.
    val cmdBus = new EventBus[CollectionCommand[Node]]
    val textBus = new EventBus[String]

    var dynamicInserter: Inserter = text <-- textBus.events
    val commandInserter: Inserter = children.command <-- cmdBus.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)
    textBus.writer.onNext("hi")
    expectNode(div of ("Hello ", sentinel, sentinel, "hi", " world"))

    unmount()
    dynamicInserter = commandInserter
    mount(el)
    cmdBus.writer.onNext(CollectionCommand.Append(div("c1")))

    // The text node is cleared, a trailing sentinel is added for the command span, and the
    // command's Append lands before it.
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", sentinel, " world"))
  }

  // -- `children.command` -> `children.command`: a DIFFERENT command inserter taking over
  //    the same `onMountInsert` context. Unlike the reconciling inserters (child/children/
  //    text, which clear or diff on every emission), `children.command` sets up its span
  //    ONCE, and its stream replays no past commands, so a taking-over command inserter
  //    can't meaningfully rebuild the span from scratch. We therefore keep the existing
  //    span (a trailing sentinel is present) and its content, and let the new inserter's
  //    commands build on top of it. --

  it("onMountInsert: `children.command` -> `children.command` (different inserter) keeps the previous command's content") {
    val mounts = mutable.Map[String, Int]().withDefaultValue(0)
    val unmounts = mutable.Map[String, Int]().withDefaultValue(0)
    def trackedDiv(id: String): Div = div(
      id,
      onMountCallback(_ => mounts(id) += 1),
      onUnmountCallback(_ => unmounts(id) += 1)
    )

    val cmdBusA = new EventBus[CollectionCommand[Node]]
    val cmdBusB = new EventBus[CollectionCommand[Node]]

    var dynamicInserter: Inserter = children.command <-- cmdBusA.events
    val commandB: Inserter = children.command <-- cmdBusB.events

    val el = div("Hello ", onMountInsert(_ => dynamicInserter), " world")
    mount(el)

    cmdBusA.writer.onNext(CollectionCommand.Append(trackedDiv("a1")))
    cmdBusA.writer.onNext(CollectionCommand.Append(trackedDiv("a2")))
    expectNode(div of ("Hello ", sentinel, sentinel, div of "a1", div of "a2", sentinel, " world"))

    unmount()
    dynamicInserter = commandB
    mount(el)
    // Command B takes over at mount, but the span (trailing sentinel) already exists, so B
    // reuses it and A's content as-is; B's Append lands at the end of that preserved span.
    cmdBusB.writer.onNext(CollectionCommand.Append(trackedDiv("b1")))

    expectNode(div of ("Hello ", sentinel, sentinel, div of "a1", div of "a2", div of "b1", sentinel, " world"))
    // A's nodes are preserved and still mounted: they unmounted once with the element and
    // re-mounted with it (they were never removed from the DOM), so they are net-mounted.
    assert(mounts("a1") == 2 && unmounts("a1") == 1)
    assert(mounts("a2") == 2 && unmounts("a2") == 1)
  }

  it("onMountInsert: `children.command` remount with the SAME inserter preserves its content") {
    // The guard that detects a DIFFERENT command inserter taking over must NOT trip for the
    // same inserter re-mounting: `onMountInsert` preserves the DOM across unmount / remount.
    val cmdBus = new EventBus[CollectionCommand[Node]]
    val commandInserter: Inserter = children.command <-- cmdBus.events

    val el = div("Hello ", onMountInsert(_ => commandInserter), " world")
    mount(el)

    cmdBus.writer.onNext(CollectionCommand.Append(div("c1")))
    cmdBus.writer.onNext(CollectionCommand.Append(div("c2")))
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", div of "c2", sentinel, " world"))

    unmount()
    mount(el)

    // Same inserter, same span: content is preserved (not cleared, not duplicated).
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", div of "c2", sentinel, " world"))

    // And it keeps working: a further Append lands at the end of the preserved span.
    cmdBus.writer.onNext(CollectionCommand.Append(div("c3")))
    expectNode(div of ("Hello ", sentinel, sentinel, div of "c1", div of "c2", div of "c3", sentinel, " world"))
  }

}
