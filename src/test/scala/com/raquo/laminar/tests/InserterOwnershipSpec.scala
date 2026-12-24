package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.{CollectionCommand, InsertContext, Inserter}
import com.raquo.laminar.nodes.{ReactiveElement, SentinelNode}
import com.raquo.laminar.utils.{EventTracker, UnitSpec}
import org.scalajs.dom

import scala.scalajs.js

/** Content placed by an inserter follows that inserter's lifecycle, the way an element's children
  * follow the element – even when the content, or the inserter itself, came from elsewhere in the
  * same element. So on (re)activation, an inserter updates its content before that content mounts,
  * and content it no longer wants never mounts.
  */
class InserterOwnershipSpec extends UnitSpec {

  it("REFERENCE: a child moved by its mount hook leaves the next static sibling in place") {
    val tracker = createEventTracker()
    val overlay = div()
    val e = tracker.createSpan("E", onMountCallback(ctx => overlay.amend(ctx.thisNode)))
    val f = tracker.createSpan("F")
    tracker.clear()

    mount(div(overlay, div(e, f)))
    tracker.assertEvents(
      _.mounted("E"),
      _.mounted("F")
    ).clear()
    expectNode(div.of(div.of(span of "E"), div.of(span of "F")))
  }

  it("a list keeps placing siblings when the first item's mount hook moves it to another parent") {
    val tracker = createEventTracker()
    val overlay = div()
    val e = tracker.createSpan("E", onMountCallback(ctx => overlay.amend(ctx.thisNode)))
    val f = tracker.createSpan("F")
    tracker.clear()
    val items = Var(List(e, f))

    mount(div(overlay, div(children <-- items.signal)))
    tracker.assertEvents(
      _.mounted("E"),
      _.mounted("F")
    ).clear()
    expectNode(div.of(div.of(span of "E"), div.of(sentinel, span of "F", sentinel)))

    // --

    items.set(List(e, f))
    tracker.assertNoEvents.clear()
    expectNode(div.of(div.of(), div.of(sentinel, span of "E", span of "F", sentinel)))

    // --

    items.set(Nil)
    tracker.assertEvents(
      _.unmounted("E"),
      _.unmounted("F")
    ).clear()
    expectNode(div.of(div.of(), div.of(sentinel, sentinel)))
  }

  it("REFERENCE: ReplaceAll without diffing keeps siblings inside a nested list after a mount hook moves an item") {
    checkSiblingPlacement(Some(false))
  }

  it("ReplaceAll with diffing keeps siblings inside a nested list after a mount hook moves an item") {
    checkSiblingPlacement(Some(true))
  }

  it("children keeps siblings inside a nested list after a mount hook moves an item") {
    checkSiblingPlacement(None)
  }

  private def checkSiblingPlacement(minimizeDiff: Option[Boolean]): Unit = {
    val tracker = createEventTracker()
    val host = div()
    val e = tracker.createSpan("E", onMountCallback(ctx => host.amend(ctx.thisNode)))
    val f = tracker.createSpan("F")
    tracker.clear()
    val items = new EventBus[List[HtmlElement]]
    val inner = minimizeDiff match {
      case None => children <-- items.events
      case Some(diff) => children.command <-- items.events.map(CollectionCommand.ReplaceAll(_, diff))
    }
    host.amend(children <-- Val(List(inner)), "end")
    mount(host)

    items.emit(List(e, f))
    tracker.assertEvents(
      _.mounted("E"),
      _.mounted("F")
    ).clear()
    expectNode(div.of(sentinel, sentinel, span of "F", sentinel, sentinel, "end", span of "E"))

    // --

    items.emit(Nil)
    tracker.assertEvents(_.unmounted("F")).clear()
    expectNode(div.of(sentinel, sentinel, sentinel, sentinel, "end", span of "E"))
  }

  it("a nested child moved by its mount hook stays active when the old list drops it") {
    val tracker = createEventTracker()
    val overlay = div()
    val e = tracker.createSpan("E", onMountCallback(ctx => overlay.amend(ctx.thisNode)))
    tracker.clear()
    val items = Var(List[Inserter](child <-- Val(e)))

    mount(div(overlay, children <-- items.signal))
    tracker.assertEvents(_.mounted("E")).clear()
    expectNode(div.of(div.of(span of "E"), sentinel, sentinel, sentinel, sentinel))

    // --

    items.set(Nil)
    tracker.assertNoEvents.clear()
    expectNode(div.of(div.of(span of "E"), sentinel, sentinel))

    // --

    unmount()
    tracker.assertEvents(_.unmounted("E")).clear()
  }

  /** Shows `host` inside a mounted root while `show` is true, to unmount / remount it. */
  private class Toggle(host: HtmlElement, rootMods: Modifier[Div]*) {
    val show: Var[Boolean] = Var(true)
    val root: Div = div(child.maybe <-- show.signal.map(if (_) Some(host) else None)).amend(rootMods: _*)
  }

  /** Logs whether the element is in the document when it mounts and unmounts. */
  private def logConnected(tracker: EventTracker, id: String): Modifier[HtmlElement] = {
    onMountUnmountCallback(
      c => tracker.logRaw(s"mount-connected:$id:${dom.document.contains(c.thisNode.ref)}"),
      el => tracker.logRaw(s"unmount-connected:$id:${dom.document.contains(el.ref)}")
    )
  }

  // -- An inserter takes a node from elsewhere in the same element --

  it("REFERENCE: an element's inserter drops a node it took, before that node can mount") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val showE = Var(false)
    val host = div(e, div(child.maybe <-- showE.signal.map(if (_) Some(e) else None)))
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("the inner div's inserter takes e:") {
      showE.set(true)
      tracker.assertNoEvents.clear()
    }

    withClue("unmount, then the inserter stops wanting e while inactive:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      showE.set(false)
      tracker.assertNoEvents.clear()
    }

    withClue("remount: the inserter drops e before e can mount:") {
      t.show.set(true)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(div.of(sentinel, emptyCommentNode))))
    }
  }

  it("an inserter drops a node it took from an earlier sibling, before that node can mount") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val showE = Var(false)
    val host = div(e, child.maybe <-- showE.signal.map(if (_) Some(e) else None))
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("the inserter takes e:") {
      showE.set(true)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, div of "e")))
    }

    withClue("unmount, then the inserter stops wanting e while inactive:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      showE.set(false)
      tracker.assertNoEvents.clear()
    }

    withClue("remount: the inserter drops e before e can mount:") {
      t.show.set(true)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, emptyCommentNode)))
    }
  }

  it("a list drops a dynamic inserter it took from an earlier sibling, before that inserter can steal") {
    // If `dyn` was activated before the list dropped it, it would steal e from L3, and then take
    // e down with it when the list removes it.
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val claimE = Var[Option[HtmlElement]](None)
    val dyn: Inserter = child.maybe <-- claimE.signal
    val items = Var[List[Inserter]](Nil)
    val host = div(dyn, children <-- items.signal)
    val items3 = Var[List[HtmlElement]](Nil)
    val t = new Toggle(host, div("L3", children <-- items3.signal))
    mount(t.root)

    withClue("the list takes dyn, then the host unmounts:") {
      items.set(List(dyn))
      t.show.set(false)
      tracker.assertNoEvents.clear()
    }

    withClue("while inactive, the list stops wanting dyn, and dyn would claim e, which L3 shows:") {
      Var.set(items -> Nil, claimE -> Some(e))
      items3.set(List(e))
      tracker.assertEvents(_.mounted("e")).clear()
    }

    withClue("remount: the list drops dyn before dyn can run, so e stays in L3:") {
      t.show.set(true)
      tracker.assertNoEvents.clear()
      expectNode(
        div.of(
          sentinel,
          div.of(sentinel, sentinel),
          div.of("L3", sentinel, div of "e", sentinel)
        )
      )
    }
  }

  it("a dynamic item drops a node it took from its own list, before that node can mount") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val showE = Var(false)
    val dyn: Inserter = child.maybe <-- showE.signal.map(if (_) Some(e) else None)
    val items = Var[List[Inserter]](List(e))
    val host = div(children <-- items.signal)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("dyn joins the list after e, then takes e, then the list only keeps dyn:") {
      items.set(List(e, dyn))
      showE.set(true)
      items.set(List(dyn))
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, sentinel, div of "e", sentinel, sentinel)))
    }

    withClue("unmount, then dyn stops wanting e while inactive:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      showE.set(false)
      tracker.assertNoEvents.clear()
    }

    withClue("remount: dyn drops e before e can mount:") {
      t.show.set(true)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, sentinel, emptyCommentNode, sentinel, sentinel)))
    }
  }

  it("onMountInsert drops a node it took from an earlier sibling, before that node can mount") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val showE = Var(true)
    val host = div(e, onMountInsert(_ => child.maybe <-- showE.signal.map(if (_) Some(e) else None)))
    val t = new Toggle(host)

    withClue("mount: onMountInsert takes e, which stays mounted:") {
      mount(t.root)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, div.of(sentinel, sentinel, div of "e")))
    }

    withClue("unmount, then the inserter stops wanting e while inactive:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      showE.set(false)
      tracker.assertNoEvents.clear()
    }

    withClue("remount: onMountInsert re-renders and drops e before e can mount:") {
      t.show.set(true)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, sentinel, emptyCommentNode)))
    }
  }

  // -- Moves while the owner is activating or deactivating --

  it("an item a list takes during activation, from a later sibling, still mounts") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val items = Var[List[HtmlElement]](Nil)
    val host = div(children <-- items.signal, e)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("the list wants e while unmounted:") {
      t.show.set(false)
      items.set(List(e))
      tracker.assertEvents(_.unmounted("e")).clear()
    }

    withClue("remount: the list takes e before e's own turn to mount – e must still mount:") {
      t.show.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, div.of(sentinel, div of "e", sentinel)))
    }

    withClue("e follows the list's lifecycle now:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      t.show.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
    }
  }

  it("a dynamic inserter a list takes during activation, from a later sibling, still mounts") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val dyn: Inserter = child <-- Val(e)
    val items = Var[List[Inserter]](Nil)
    val host = div(children <-- items.signal, dyn)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("the list wants dyn while unmounted:") {
      t.show.set(false)
      items.set(List(dyn))
      tracker.assertEvents(_.unmounted("e")).clear()
    }

    withClue("remount: the list takes dyn before dyn's own turn to mount – e must still mount:") {
      t.show.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, div.of(sentinel, sentinel, div of "e", sentinel, sentinel)))
    }

    withClue("dyn follows the list's lifecycle now:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      t.show.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
    }
  }

  it("an element moved to another mounted element during activation, before its own turn, still mounts") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val target = div("TARGET")
    val host = div(onMountCallback(_ => target.amend(e)), e)

    mount(div(target, host))
    tracker.assertEvents(_.mounted("e")).clear()
    expectNode(div.of(div.of("TARGET", div of "e"), div))

    withClue("e follows its new parent's lifecycle:") {
      unmount()
      tracker.assertEvents(_.unmounted("e")).clear()
    }
  }

  it("an element moved to another mounted element during deactivation, after its own turn, mounts again") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val target = div("TARGET")
    val host = div(e, onUnmountCallback(_ => target.amend(e)))
    val t = new Toggle(host, target)
    mount(t.root)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("unmount host: e unmounts with it, then its callback moves e into mounted target:") {
      t.show.set(false)
      tracker.assertEvents(
        _.unmounted("e"),
        _.mounted("e") // arrived in target
      ).clear()
      expectNode(div.of(sentinel, emptyCommentNode, div.of("TARGET", div of "e")))
    }

    withClue("e follows its new parent's lifecycle:") {
      t.show.set(true)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div, div.of("TARGET", div of "e")))
      unmount()
      tracker.assertEvents(_.unmounted("e")).clear()
    }
  }

  // -- Moving a group: like moving an element, it unmounts before leaving the document, and
  //    mounts after arriving in it --

  it("a group moved from an unmounted element into a mounted list mounts only fresh content, in the document") {
    val tracker = createEventTracker()
    val num = Var(1)
    val dyn: Inserter = child <-- num.signal.map(n => tracker.createSpan(s"x$n", logConnected(tracker, s"x$n")))
    val h1 = div(dyn)
    val items = Var[List[Inserter]](Nil)
    val t = new Toggle(h1, div("LIST", children <-- items.signal))

    withClue("mount:") {
      mount(t.root)
      tracker.assertEvents(
        _.elementCreated("x1"),
        _.mounted("x1"),
        _.rawEvent("mount-connected:x1:true")
      ).clear()
    }

    withClue("unmount h1, then the value changes while inactive:") {
      t.show.set(false)
      tracker.assertEvents(
        _.unmounted("x1"),
        _.rawEvent("unmount-connected:x1:true")
      ).clear()
      num.set(2)
      tracker.assertNoEvents.clear()
    }

    withClue("the mounted list takes the group: only x2 mounts, once it's in the document:") {
      items.set(List(dyn))
      tracker.assertEvents(
        _.elementCreated("x2"),
        _.mounted("x2"),
        _.rawEvent("mount-connected:x2:true")
      ).clear()
      expectNode(
        div.of(
          sentinel,
          emptyCommentNode, // h1 is hidden
          div.of("LIST", sentinel, sentinel, span of "x2", sentinel, sentinel)
        )
      )
    }
  }

  it("a group moved from a mounted list onto a detached element unmounts its content while still in the document") {
    val tracker = createEventTracker()
    val dyn: Inserter = child <-- Val(tracker.createSpan("x", logConnected(tracker, "x")))
    val items = Var[List[Inserter]](List(dyn))
    val detached = div("DETACHED")
    mount(div(children <-- items.signal))
    tracker.assertEvents(
      _.elementCreated("x"),
      _.mounted("x"),
      _.rawEvent("mount-connected:x:true")
    ).clear()

    withClue("the detached element takes the group: x unmounts before leaving the document:") {
      detached.amend(dyn)
      items.set(Nil) // no-op removal: the span already left the list
      tracker.assertEvents(
        _.unmounted("x"),
        _.rawEvent("unmount-connected:x:true")
      ).clear()
      expectNode(div.of(sentinel, sentinel))
      expectNode(detached.ref, div.of("DETACHED", sentinel, span of "x", sentinel))
    }
  }

  // -- Kept items (a leaving nested item releases the nodes that the list keeps) --

  it("a node kept from a leaving dynamic item follows the list's lifecycle afterwards") {
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()
    val g: Inserter = children <-- Val(List(b))
    val items = Var[List[Inserter]](List(g, a))
    val t = new Toggle(div(children <-- items.signal))

    withClue("mount:") {
      mount(t.root)
      tracker.assertEvents(_.mounted("b"), _.mounted("a")).clear()
    }

    withClue("(G(b), a) -> (a, b): G leaves, b stays mounted:") {
      items.set(List(a, b))
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, div of "a", div of "b", sentinel)))
    }

    withClue("unmount, then the list stops wanting b while inactive:") {
      t.show.set(false)
      // #Note: b joined the list's owner when it was kept, so it follows a.
      tracker.assertEvents(_.unmounted("a"), _.unmounted("b")).clear()
      items.set(List(a))
      tracker.assertNoEvents.clear()
    }

    withClue("remount: the list drops b before b can mount:") {
      t.show.set(true)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of(sentinel, div.of(sentinel, div of "a", sentinel)))
    }
  }

  it("a node kept from two levels deep in a leaving dynamic item follows the list's lifecycle afterwards") {
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    tracker.clear()
    val g: Inserter = children <-- Val(List[Inserter](c, child <-- Val(b)))
    val items = Var[List[Inserter]](List(g, a))
    val t = new Toggle(div(children <-- items.signal))

    withClue("mount:") {
      mount(t.root)
      tracker.assertEvents(_.mounted("c"), _.mounted("b"), _.mounted("a")).clear()
    }

    withClue("((c, child <-- b), a) -> (a, b): G and its nested group leave, b stays mounted:") {
      items.set(List(a, b))
      tracker.assertEvents(_.unmounted("c")).clear()
      expectNode(div.of(sentinel, div.of(sentinel, div of "a", div of "b", sentinel)))
    }

    withClue("unmount, then the list stops wanting b while inactive:") {
      t.show.set(false)
      // #Note: b joined the list's owner when it was kept, so it follows a.
      tracker.assertEvents(_.unmounted("a"), _.unmounted("b")).clear()
      items.set(List(a))
      tracker.assertNoEvents.clear()
    }

    withClue("remount: the list drops b before b can mount:") {
      t.show.set(true)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of(sentinel, div.of(sentinel, div of "a", sentinel)))
    }
  }

  // -- Owner changes within one element --

  it("a list item that becomes a static child of the same element follows the element afterwards") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val items = Var[List[HtmlElement]](List(e))
    val outer = Var[List[Inserter]](List(children <-- items.signal))
    val host = div(children <-- outer.signal)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("the element takes e from its nested list, as a static child:") {
      host.amend(e)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, sentinel, sentinel, sentinel, div of "e")))
    }

    withClue("the nested list's group leaves, e stays mounted:") {
      outer.set(Nil)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div.of(sentinel, sentinel, div of "e")))
    }

    withClue("unmount and remount: e follows the element:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      t.show.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
    }
  }

  // -- Nesting --

  it("a list nested three levels deep drops a group it no longer wants, before that group can render") {
    val tracker = createEventTracker()
    val num = Var(1)
    val g3: Inserter = child <-- num.signal.map(n => tracker.createSpan(s"x$n"))
    val items2 = Var[List[Inserter]](List(g3))
    val g2: Inserter = children <-- items2.signal
    val g1: Inserter = children <-- Val(List(g2))
    val t = new Toggle(div(children <-- Val(List(g1))))

    withClue("mount:") {
      mount(t.root)
      tracker.assertEvents(_.elementCreated("x1"), _.mounted("x1")).clear()
    }

    withClue("unmount, then while inactive, g2 stops wanting g3, and g3's value changes:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("x1")).clear()
      Var.set(items2 -> Nil, num -> 2)
      tracker.assertNoEvents.clear()
    }

    withClue("remount: g2 drops g3 before g3 can render or mount anything:") {
      t.show.set(true)
      tracker.assertNoEvents.clear()
      expectNode(
        div.of(
          sentinel,
          div.of(
            sentinel, // host list
            sentinel, // g1
            sentinel, // g2
            sentinel, // g2 end
            sentinel, // g1 end
            sentinel // host list end
          )
        )
      )
    }
  }

  // -- Mount order --

  it("an inserter's content mounts at the inserter's position among its element's modifiers") {
    // #Note: Like static children, dynamic content mounts as part of its inserter's turn, both on
    //  first mount and on remount, so `div(child <-- x, onMountCallback(...))` mounts x first.
    val tracker = createEventTracker()
    val x = tracker.createSpan("x")
    tracker.clear()
    val host = tracker.createDiv(
      "host",
      child <-- Val(x),
      onMountCallback(_ => tracker.logRaw("host-callback"))
    )
    tracker.clear()
    val t = new Toggle(host)

    withClue("first mount:") {
      mount(t.root)
      tracker.assertEvents(
        _.mounted("host"),
        _.mounted("x"),
        _.rawEvent("host-callback")
      ).clear()
    }

    withClue("remount:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("host"), _.unmounted("x")).clear()
      t.show.set(true)
      tracker.assertEvents(
        _.mounted("host"),
        _.mounted("x"),
        _.rawEvent("host-callback")
      ).clear()
    }
  }

  // -- An inserter leaves alone a node that another inserter in the same element took from it --

  it("REFERENCE: children <-- leaves alone a node that a sibling inserter took from it") {
    val tracker = createEventTracker()
    val e = tracker.createSpan("e")
    tracker.clear()
    val items = Var[List[Inserter]](List(e))
    val takeE = Var(false)
    val host = div(
      children <-- items.signal,
      child.maybe <-- takeE.signal.map(if (_) Some(e) else None)
    )
    mount(host)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("child.maybe <-- takes e:") {
      takeE.set(true)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e"))
    }

    withClue("the list drops e: e stays in child.maybe <--'s spot:") {
      withCollectedAirstreamErrors { errors =>
        items.set(Nil)
        assert(errors.isEmpty, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e"))
    }
  }

  it("children.command <-- Remove leaves alone a node that a sibling inserter took from it") {
    val tracker = createEventTracker()
    val e = tracker.createSpan("e")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val takeE = Var(false)
    val host = div(
      children.command <-- bus.events,
      child.maybe <-- takeE.signal.map(if (_) Some(e) else None)
    )
    mount(host)

    withClue("Append e, then child.maybe <-- takes e:") {
      bus.emit(CollectionCommand.Append(e))
      takeE.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e"))
    }

    withClue("Remove e: e stays in child.maybe <--'s spot:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Remove(e))
        assert(errors.isEmpty, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e"))
    }

    withClue("e still follows child.maybe <--'s lifecycle:") {
      takeE.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, emptyCommentNode))
    }
  }

  it("children.command <-- Replace refuses to replace a node that a sibling inserter took from it") {
    val tracker = createEventTracker()
    val e = tracker.createSpan("e")
    val f = tracker.createSpan("f")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val takeE = Var(false)
    val host = div(
      children.command <-- bus.events,
      child.maybe <-- takeE.signal.map(if (_) Some(e) else None)
    )
    mount(host)

    withClue("Append e, then child.maybe <-- takes e:") {
      bus.emit(CollectionCommand.Append(e))
      takeE.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e"))
    }

    withClue("Replace(e, f): refused and reported, e stays in child.maybe <--'s spot:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Replace(e, f))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("old node not found in this inserter"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e"))
    }

    withClue("e still follows child.maybe <--'s lifecycle:") {
      takeE.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, emptyCommentNode))
    }
  }

  it("children.command <-- Remove leaves alone a node that its own enclosing list took from it") {
    val tracker = createEventTracker()
    val e = tracker.createSpan("e")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val command: Inserter = children.command <-- bus.events
    val items = Var[List[Inserter]](List(command))
    val host = div(children <-- items.signal)
    mount(host)

    withClue("Append e, then the enclosing list takes e:") {
      bus.emit(CollectionCommand.Append(e))
      items.set(List(command, e))
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e", sentinel))
    }

    withClue("Remove e: e stays in the list:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Remove(e))
        assert(errors.isEmpty, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e", sentinel))
    }

    withClue("e still follows the list's lifecycle:") {
      items.set(List(command))
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel))
    }
  }

  it("children.command <-- Replace refuses to replace a node that its own enclosing list took from it") {
    val tracker = createEventTracker()
    val e = tracker.createSpan("e")
    val f = tracker.createSpan("f")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val command: Inserter = children.command <-- bus.events
    val items = Var[List[Inserter]](List(command))
    val host = div(children <-- items.signal)
    mount(host)

    withClue("Append e, then the enclosing list takes e:") {
      bus.emit(CollectionCommand.Append(e))
      items.set(List(command, e))
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e", sentinel))
    }

    withClue("Replace(e, f): refused and reported, e stays in the list:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Replace(e, f))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("old node not found in this inserter"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e", sentinel))
    }

    withClue("RemoveAll leaves e alone:") {
      bus.emit(CollectionCommand.RemoveAll)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "e", sentinel))
    }

    withClue("e still follows the list's lifecycle:") {
      items.set(List(command))
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel))
    }
  }

  it("children.command <-- Remove leaves alone a node that a sibling item in its list took from it") {
    val tracker = createEventTracker()
    val e = tracker.createSpan("e")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val takeE = Var(false)
    val host = div(
      children <-- Val(List[Inserter](
        children.command <-- bus.events,
        child.maybe <-- takeE.signal.map(if (_) Some(e) else None)
      ))
    )
    mount(host)

    withClue("Append e, then the sibling child.maybe <-- takes e:") {
      bus.emit(CollectionCommand.Append(e))
      takeE.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, span of "e", sentinel, sentinel))
    }

    withClue("Remove e: e stays in child.maybe <--'s spot:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Remove(e))
        assert(errors.isEmpty, s"errors: ${errors.mkString("; ")}")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, span of "e", sentinel, sentinel))
    }

    withClue("e still follows child.maybe <--'s lifecycle:") {
      takeE.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, emptyCommentNode, sentinel, sentinel))
    }
  }

  it("children.command <-- Replace refuses to replace a node that a sibling item in its list took from it") {
    val tracker = createEventTracker()
    val e = tracker.createSpan("e")
    val f = tracker.createSpan("f")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[HtmlElement]]
    val takeE = Var(false)
    val host = div(
      children <-- Val(List[Inserter](
        children.command <-- bus.events,
        child.maybe <-- takeE.signal.map(if (_) Some(e) else None)
      ))
    )
    mount(host)

    withClue("Append e, then the sibling child.maybe <-- takes e:") {
      bus.emit(CollectionCommand.Append(e))
      takeE.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, span of "e", sentinel, sentinel))
    }

    withClue("Replace(e, f): refused and reported, e stays in child.maybe <--'s spot:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Replace(e, f))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("old node not found in this inserter"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, span of "e", sentinel, sentinel))
    }

    withClue("RemoveAll leaves e alone:") {
      bus.emit(CollectionCommand.RemoveAll)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, span of "e", sentinel, sentinel))
    }

    withClue("e still follows child.maybe <--'s lifecycle:") {
      takeE.set(false)
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, emptyCommentNode, sentinel, sentinel))
    }
  }

  // -- Ownership cycles: an inserter can't be placed inside its own content --

  it("REFERENCE: an element can't be moved into its own descendant") {
    val tracker = createEventTracker()
    val y = tracker.createDiv("y")
    val x = tracker.createDiv("x", y)
    tracker.clear()
    val host = div(x)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("x"), _.mounted("y")).clear()

    withClue("move x into y: the DOM refuses, and it's reported:") {
      withCollectedAirstreamErrors { errors =>
        y.amend(x)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("HierarchyRequestError"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(host.ref, div.of(div.of("x", div of "y")))
    }

    withClue("x still follows host's lifecycle:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("x"), _.unmounted("y")).clear()
    }
  }

  it("an inserter can't be moved into an element that it renders") {
    val tracker = createEventTracker()
    val y = tracker.createDiv("y")
    val x = tracker.createDiv("x", y)
    tracker.clear()
    val g: Inserter = children <-- Val(List(x))
    val host = div(g)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("x"), _.mounted("y")).clear()

    withClue("move g into y: refused and reported, like for an element:") {
      withCollectedAirstreamErrors { errors =>
        y.amend(g)
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("its own content"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(host.ref, div.of(sentinel, div.of("x", div of "y"), sentinel))
    }

    withClue("g and its content still follow host's lifecycle:") {
      t.show.set(false)
      tracker.assertEvents(_.unmounted("x"), _.unmounted("y")).clear()
      t.show.set(true)
      tracker.assertEvents(_.mounted("x"), _.mounted("y")).clear()
    }
  }

  it("a list can't be rendered by its own item") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    tracker.clear()
    val innerItems = Var[List[Inserter]](Nil)
    val inner: Inserter = children <-- innerItems.signal
    val outerItems = Var[List[Inserter]](List(a, inner))
    val outer: Inserter = children <-- outerItems.signal
    val host = div(outer)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("a")).clear()
    expectNode(host.ref, div.of(sentinel, span of "a", sentinel, sentinel, sentinel))

    withClue("the inner list tries to render the outer list: refused and reported:") {
      withCollectedAirstreamErrors { errors =>
        innerItems.set(List(outer))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("its own content"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(host.ref, div.of(sentinel, span of "a", sentinel, sentinel, sentinel))
    }

    withClue("the outer list is still live, and follows host's lifecycle:") {
      outerItems.set(List(a))
      tracker.assertNoEvents.clear()
      expectNode(host.ref, div.of(sentinel, span of "a", sentinel))
      t.show.set(false)
      tracker.assertEvents(_.unmounted("a")).clear()
    }
  }

  it("a list can't be rendered as its own item") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    tracker.clear()
    val items = Var[List[Inserter]](List(a))
    lazy val list: Inserter = children <-- items.signal
    val host = div(list)
    val t = new Toggle(host)
    mount(t.root)
    tracker.assertEvents(_.mounted("a")).clear()

    withClue("the list tries to render itself: refused and reported:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(a, list))
        assert(errors.size == 1, s"errors: ${errors.mkString("; ")}")
        assert(errors.head.getMessage.contains("its own content"), errors.head.getMessage)
      }
      tracker.assertNoEvents.clear()
      expectNode(host.ref, div.of(sentinel, span of "a", sentinel))
    }

    withClue("the list is still live, and follows host's lifecycle:") {
      val b = tracker.createSpan("b")
      items.set(List(b))
      // #Note: `children <--` places new items before it removes the ones it no longer has.
      tracker.assertEvents(
        _.elementCreated("b"),
        _.mounted("b"),
        _.unmounted("a")
      ).clear()
      expectNode(host.ref, div.of(sentinel, span of "b", sentinel))
      t.show.set(false)
      tracker.assertEvents(_.unmounted("b")).clear()
    }
  }

  // -- Public API --

  it("a context can only be made from a sentinel that was placed with DomApi") {
    // Placing the sentinel with DomApi gives it an owner. Without one, the context's content
    // would never mount.
    val el = div()
    val sentinelNode = new SentinelNode

    val thrown = intercept[Exception] {
      InsertContext.unsafeMakeReservedSpotContext(sentinelNode, initialParentNode = el, initialSlotName = js.undefined)
    }
    assert(thrown.getMessage.contains("must be placed into initialParentNode (using DomApi)"))

    DomApi.appendChild(parent = el, owner = el, child = sentinelNode, slotName = js.undefined)
    val ctx = InsertContext.unsafeMakeReservedSpotContext(sentinelNode, initialParentNode = el, initialSlotName = js.undefined)
    assert(ctx.sentinelNode eq sentinelNode)
  }

  it("numDynamicSubscriptions with includeInserters counts nested inserters, at their current place") {
    // Like for static children, only the content's pilots are counted, not the content's own
    // bindings: `b`'s mount callback is not counted.
    val a = div("a")
    val b = div("b", onMountCallback(_ => ()))
    val c = div("c")
    val innerItems = Var(List(b, c))
    val inner: Inserter = children <-- innerItems.signal
    val el = div(children <-- Val(List[Inserter](a, inner)))
    val other = div()
    mount(div(el, other))

    def count(element: HtmlElement): Int = {
      ReactiveElement.numDynamicSubscriptions(element, includeInserters = true)
    }

    withClue("initial:") {
      expectNode(div.of(
        div.of(sentinel, div of "a", sentinel, div of "b", div of "c", sentinel, sentinel),
        div
      ))
      // Only the outer sentinel's pilot is in the element's own owner.
      assert(ReactiveElement.numDynamicSubscriptions(el, includeInserters = false) == 1)
      // - el: the outer sentinel's pilot
      // - outer sentinel: the outer inserter's sub, a's pilot, the inner sentinel's pilot
      // - inner sentinel: the inner inserter's sub, b's and c's pilots
      assert(count(el) == 7)
    }

    withClue("the nested list drops c:") {
      innerItems.set(List(b))
      expectNode(div.of(
        div.of(sentinel, div of "a", sentinel, div of "b", sentinel, sentinel),
        div
      ))
      assert(count(el) == 6)
    }

    withClue("the nested list moves to another element, and is only counted there:") {
      other.amend(inner)
      expectNode(div.of(
        div.of(sentinel, div of "a", sentinel),
        div.of(sentinel, div of "b", sentinel)
      ))
      assert(count(el) == 3)
      // - other: the inner sentinel's pilot
      // - inner sentinel: the inner inserter's sub, b's pilot
      assert(count(other) == 3)
    }
  }
}
