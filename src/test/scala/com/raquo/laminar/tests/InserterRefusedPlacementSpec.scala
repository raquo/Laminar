package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.inserters.{CollectionCommand, DynamicInserter, Inserter}
import com.raquo.laminar.nodes.SentinelNode
import com.raquo.laminar.utils.UnitSpec

import scala.scalajs.js

/** When an item can't be placed (e.g. an element into its own descendant, or an inserter into
  * its own content), the error is reported, and the inserter skips that item: the rest of the
  * update is applied correctly, inside the inserter's span, as if the item wasn't there.
  */
class InserterRefusedPlacementSpec extends UnitSpec {

  /** Shows `host` inside a mounted root while `show` is true, to unmount it. */
  private class Toggle(host: HtmlElement) {
    val show: Var[Boolean] = Var(true)
    val root: Div = div(child.maybe <-- show.signal.map(if (_) Some(host) else None))
  }

  it("REFERENCE: children.command <-- skips an element that the DOM refuses, and places the rest") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val c = tracker.createSpan("c")
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val y = tracker.createDiv("y", children.command <-- bus.events)
    val x = tracker.createDiv("x", y)
    tracker.clear()
    mount(div(x))
    tracker.assertEvents(_.mounted("x"), _.mounted("y")).clear()

    withClue("ReplaceAll [a, x, c]: x is refused, a and c are placed:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.ReplaceAll(List(a, x, c), minimizeDiff = true))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      tracker.assertEvents(_.mounted("a"), _.mounted("c")).clear()
      expectNode(y.ref, div.of("y", sentinel, span of "a", span of "c", sentinel))
    }
  }

  it("children <-- skips an element that the DOM refuses, and places the rest in its span") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val c = tracker.createSpan("c")
    val d = tracker.createSpan("d")
    val items = Var[List[Inserter]](List(a))
    val y = tracker.createDiv("y", children <-- items.signal)
    val x = tracker.createDiv("x", y)
    tracker.clear()
    val t = new Toggle(div(x))
    mount(t.root)
    tracker.assertEvents(_.mounted("x"), _.mounted("y"), _.mounted("a")).clear()

    withClue("[a, x, c]: x is refused, c is placed after a:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(a, x, c))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      tracker.assertEvents(_.mounted("c")).clear()
      expectNode(y.ref, div.of("y", sentinel, span of "a", span of "c", sentinel))
    }

    withClue("[a, x, c, d]: x is refused again, d is placed after c:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(a, x, c, d))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertEvents(_.mounted("d")).clear()
      expectNode(y.ref, div.of("y", sentinel, span of "a", span of "c", span of "d", sentinel))
    }

    withClue("Nil: every item is removed:") {
      withCollectedAirstreamErrors { errors =>
        items.set(Nil)
        assert(errors.isEmpty, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertEvents(_.unmounted("a"), _.unmounted("c"), _.unmounted("d")).clear()
      expectNode(y.ref, div.of("y", sentinel, sentinel))
    }

    withClue("unmount:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("x"), _.unmounted("y")).clear()
    }
  }

  it("children <-- removes the items it no longer has, even if a new item before them is refused") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    val items = Var[List[Inserter]](List(a, b))
    val y = tracker.createDiv("y", children <-- items.signal)
    val x = tracker.createDiv("x", y)
    // x has a next sibling, so placing anything right after x in y would fail.
    val z = tracker.createDiv("z")
    tracker.clear()
    mount(div(
      x,
      z
    ))
    tracker.assertEvents(_.mounted("x"), _.mounted("y"), _.mounted("a"), _.mounted("b"), _.mounted("z")).clear()

    withClue("[x, c]: x is refused, c replaces a and b:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(x, c))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      // #Note: `children <--` places new items before it removes the ones it no longer has.
      tracker.assertEvents(_.mounted("c"), _.unmounted("a"), _.unmounted("b")).clear()
      expectNode(y.ref, div.of("y", sentinel, span of "c", sentinel))
    }

    withClue("[c]: no stale items left to report:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(c))
        assert(errors.isEmpty, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertNoEvents.clear()
      expectNode(y.ref, div.of("y", sentinel, span of "c", sentinel))
    }
  }

  it("children <-- removes a leftover item after a refused one, without leaving its span") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val items = Var[List[Inserter]](List(a, b))
    val y = tracker.createDiv("y", children <-- items.signal)
    val x = tracker.createDiv("x", y)
    val z = tracker.createDiv("z")
    tracker.clear()
    mount(div(
      x,
      z
    ))
    tracker.assertEvents(_.mounted("x"), _.mounted("y"), _.mounted("a"), _.mounted("b"), _.mounted("z")).clear()

    withClue("[a, x]: x is refused, b is removed, and z (outside the span) is left alone:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(a, x))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      tracker.assertEvents(_.unmounted("b")).clear()
      expectNode(div.of(div.of("x", div.of("y", sentinel, span of "a", sentinel)), div of "z"))
    }
  }

  it("children <-- skips an item it had before, if the DOM refuses to take it back") {
    val tracker = createEventTracker()
    val x = tracker.createDiv("x")
    val c = tracker.createSpan("c")
    val d = tracker.createSpan("d")
    val items = Var[List[Inserter]](List(x, c))
    val y = tracker.createDiv("y", children <-- items.signal)
    val other = tracker.createDiv("other")
    tracker.clear()
    mount(div(
      y,
      other
    ))
    tracker.assertEvents(_.mounted("y"), _.mounted("x"), _.mounted("c"), _.mounted("other")).clear()

    withClue("other takes x, then y moves into x:") {
      other.amend(x)
      x.amend(y)
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of("other", div.of("x", div.of("y", sentinel, span of "c", sentinel)))))
    }

    withClue("[x, c, d]: x is refused, c stays, and d is placed after it:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(x, c, d))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      tracker.assertEvents(_.mounted("d")).clear()
      expectNode(
        div.of(div.of("other", div.of("x", div.of("y", sentinel, span of "c", span of "d", sentinel))))
      )
    }

    withClue("[c]: d is removed, and x is left alone:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(c))
        assert(errors.isEmpty, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertEvents(_.unmounted("d")).clear()
      expectNode(div.of(div.of("other", div.of("x", div.of("y", sentinel, span of "c", sentinel)))))
    }
  }

  it("children <-- skips an inserter refused for being placed into its own content") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    val items = Var[List[Inserter]](List(a))
    val y = tracker.createDiv("y", children <-- items.signal)
    // g renders y, so g can't go into y's list.
    val g: Inserter = children <-- Val(List[Inserter](b, y))
    tracker.clear()
    val host = div(g)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("b"), _.mounted("y"), _.mounted("a")).clear()

    withClue("y's list [a, g, c]: g is refused, c is placed after a:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(a, g, c))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(
          errors.head.getMessage.startsWith(
            "HierarchyRequestError: Can not move inserter into its own content in `div`: `#document > "
          ),
          errors.head.getMessage
        )
      }
      tracker.assertEvents(_.mounted("c")).clear()
      expectNode(
        host.ref,
        div.of(sentinel, span of "b", div.of("y", sentinel, span of "a", span of "c", sentinel), sentinel)
      )
    }

    withClue("unmount:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("b"), _.unmounted("y"), _.unmounted("a"), _.unmounted("c")).clear()
    }
  }

  // -- A refused replacement leaves the old node as it was, still mounted --

  it("child <-- keeps its current node mounted when the DOM refuses the next one") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val bus = new EventBus[HtmlElement]
    val y = tracker.createDiv("y", child <-- bus.events)
    val x = tracker.createDiv("x", y)
    tracker.clear()
    mount(div(x))
    tracker.assertEvents(_.mounted("x"), _.mounted("y")).clear()

    withClue("a:") {
      bus.emit(a)
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("x: refused, a stays mounted:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(x)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(y.ref, div.of("y", sentinel, span of "a"))
    }

    withClue("x again: refused again, a still stays mounted:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(x)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertNoEvents.clear()
      expectNode(y.ref, div.of("y", sentinel, span of "a"))
    }

    withClue("b: replaces a as usual:") {
      bus.emit(b)
      tracker.assertEvents(_.unmounted("a"), _.mounted("b")).clear()
      expectNode(y.ref, div.of("y", sentinel, span of "b"))
    }
  }

  it("children.command <-- Replace keeps the old node mounted when the DOM refuses the new one") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val y = tracker.createDiv("y", children.command <-- bus.events)
    val x = tracker.createDiv("x", y)
    tracker.clear()
    mount(div(x))
    tracker.assertEvents(_.mounted("x"), _.mounted("y")).clear()

    withClue("Append a:") {
      bus.emit(CollectionCommand.Append(a))
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("Replace(a, x): refused, a stays mounted:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Replace(a, x))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(y.ref, div.of("y", sentinel, span of "a", sentinel))
    }

    withClue("Remove a: a is still ours to remove:") {
      bus.emit(CollectionCommand.Remove(a))
      tracker.assertEvents(_.unmounted("a")).clear()
      expectNode(y.ref, div.of("y", sentinel, sentinel))
    }
  }

  it("onMountInsert removes its previous content first, so a refused node leaves the spot empty") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    var nextNode: HtmlElement = a
    val host = tracker.createDiv("host", onMountInsert(_ => nextNode))
    val x = tracker.createDiv("x", host)
    tracker.clear()
    val t = new Toggle(x)

    withClue("mount: a is placed:") {
      mount(t.root)
      tracker.assertEvents(_.mounted("x"), _.mounted("host"), _.mounted("a")).clear()
    }

    withClue("unmount:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("x"), _.unmounted("host"), _.unmounted("a")).clear()
    }

    withClue("remount with x: a is removed, then x is refused:") {
      nextNode = x
      withCollectedAirstreamErrors { errors =>
        t.show.set(true)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      // a was removed while unmounted, so it doesn't mount or unmount.
      tracker.assertEvents(_.mounted("x"), _.mounted("host")).clear()
      expectNode(host.ref, div.of("host", sentinel))
    }

    withClue("remount with b: b is placed as usual:") {
      t.show.set(false)
      nextNode = b
      t.show.set(true)
      tracker.assertEvents(
        _.unmounted("x"),
        _.unmounted("host"),
        _.mounted("x"),
        _.mounted("host"),
        _.mounted("b")
      ).clear()
      expectNode(host.ref, div.of("host", sentinel, span of "b"))
    }
  }

  it("onMountInsert removes its previous content first, so a refused inserter leaves the spot empty") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    var nextInserter: Inserter = a
    val host = tracker.createDiv("host", onMountInsert(_ => nextInserter))
    val x = tracker.createDiv("x", host)
    // g renders x, which contains host, so g can't go into host.
    val g: Inserter = children <-- Val(List[Inserter](x))
    val outer = div(g)
    tracker.clear()
    val t = new Toggle(outer)

    withClue("mount: a is placed:") {
      mount(t.root)
      tracker.assertEvents(_.mounted("x"), _.mounted("host"), _.mounted("a")).clear()
    }

    withClue("unmount:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("x"), _.unmounted("host"), _.unmounted("a")).clear()
    }

    withClue("remount with g: a is removed, then g is refused, and stays where it was:") {
      nextInserter = g
      withCollectedAirstreamErrors { errors =>
        t.show.set(true)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("its own content"), errors.head.getMessage)
      }
      // a was removed while unmounted, so it doesn't mount or unmount.
      tracker.assertEvents(_.mounted("x"), _.mounted("host")).clear()
      expectNode(outer.ref, div.of(sentinel, div.of("x", div.of("host", sentinel)), sentinel))
    }

    withClue("remount with b: b is placed as usual:") {
      t.show.set(false)
      nextInserter = b
      t.show.set(true)
      tracker.assertEvents(
        _.unmounted("x"),
        _.unmounted("host"),
        _.mounted("x"),
        _.mounted("host"),
        _.mounted("b")
      ).clear()
      expectNode(outer.ref, div.of(sentinel, div.of("x", div.of("host", sentinel, span of "b")), sentinel))
    }
  }

  // -- A group is placed all or nothing --
  // Nothing in Laminar asks a group to go after a node that's not in its new parent, so
  // these tests call `addToDynamicList` directly, as a list would.

  /** A list sentinel placed at the end of `parent`, to pass to `addToDynamicList`. */
  private def placeListSentinel(parent: HtmlElement): SentinelNode = {
    val listSentinel = new SentinelNode
    DomApi.appendChild(parent = parent, owner = parent, child = listSentinel, slotName = js.undefined)
    listSentinel
  }

  it("a group refuses to move after a node that's not in its parent, and stays as it was") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val stray = span("stray")
    tracker.clear()
    val dyn: DynamicInserter = children <-- Val(List(a))
    val host = div(dyn)
    val t = new Toggle(host)
    mount(div(
      t.root,
      div(stray)
    ))
    tracker.assertEvents(_.mounted("a")).clear()
    val listSentinel = placeListSentinel(host)

    withClue("move within its parent, after a node in another element:") {
      withCollectedAirstreamErrors { errors =>
        val isPlaced = dyn.addToDynamicList(host, listSentinel, afterRef = stray.ref, listSlotName = js.undefined)
        assert(!isPlaced)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("NotFoundError"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      // The group didn't get a list item's trailing sentinel either.
      expectNode(host.ref, div.of(sentinel, span of "a", sentinel, sentinel))
    }

    withClue("the group still follows host's lifecycle:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("a")).clear()
    }
  }

  it("a group refuses to move to another parent after a node that's not in it, and stays as it was") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    tracker.clear()
    val dyn: DynamicInserter = children <-- Val(List(a))
    val host = div(dyn)
    val other = div("other")
    val t = new Toggle(host)
    mount(div(
      t.root,
      other
    ))
    tracker.assertEvents(_.mounted("a")).clear()
    val listSentinel = placeListSentinel(other)

    withClue("move to other, after a node in host:") {
      withCollectedAirstreamErrors { errors =>
        val isPlaced = dyn.addToDynamicList(other, listSentinel, afterRef = a.ref, listSlotName = js.undefined)
        assert(!isPlaced)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("NotFoundError"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(host.ref, div.of(sentinel, span of "a", sentinel))
      expectNode(other.ref, div.of("other", sentinel))
    }

    withClue("the group still follows host's lifecycle:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("a")).clear()
    }
  }

  it("a new group refuses to go after a node that's not in its parent, and can be placed later") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val stray = span("stray")
    tracker.clear()
    val dyn: DynamicInserter = children <-- Val(List(a))
    val host = div("host")
    mount(div(
      host,
      div(stray)
    ))
    val listSentinel = placeListSentinel(host)

    withClue("create the group after a node in another element:") {
      withCollectedAirstreamErrors { errors =>
        val isPlaced = dyn.addToDynamicList(host, listSentinel, afterRef = stray.ref, listSlotName = js.undefined)
        assert(!isPlaced)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("NotFoundError"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(host.ref, div.of("host", sentinel))
    }

    withClue("the inserter is placed normally afterwards:") {
      host.amend(dyn)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(host.ref, div.of("host", sentinel, sentinel, span of "a", sentinel))
    }
  }
}
