package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.ReadinessGate
import com.raquo.laminar.inserters.Inserter
import com.raquo.laminar.utils.UnitSpec

/** Placing an inserter's content again exactly where it already is, e.g. `host.amend(e)` when the
  * inserter's span ends `host`, changes nothing in the DOM, but the content now belongs to its
  * new owner. The inserter must leave it alone afterwards, as it would if the placement had
  * moved it.
  *
  * Each REFERENCE adds a sibling after the inserter, so the same placement does move the content.
  */
class InserterReplaceInPlaceSpec extends UnitSpec {

  // -- child <-- --

  it("child <-- leaves alone a node placed again where it was") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    val y = tracker.createDiv("y")
    tracker.clear()
    val bus = new EventBus[HtmlElement]
    val host = div(child <-- bus.events)
    mount(host)

    withClue("the inserter renders e, then host takes e in place:") {
      bus.emit(e)
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, div of "e"))
    }

    withClue("the inserter renders x, and e stays in host:") {
      bus.emit(x)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(div.of(sentinel, div of "x", div of "e"))
    }

    withClue("the inserter renders y in place of x, and e still stays:") {
      bus.emit(y)
      tracker.assertEvents(
        _.unmounted("x"),
        _.mounted("y")
      ).clear()
      expectNode(div.of(sentinel, div of "y", div of "e"))
    }
  }

  it("REFERENCE: child <-- leaves alone a node moved after its sibling") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[HtmlElement]
    val host = div(child <-- bus.events, span("s"))
    mount(host)

    withClue("the inserter renders e, then host takes e:") {
      bus.emit(e)
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, span of "s", div of "e"))
    }

    withClue("the inserter renders x, and e stays in host:") {
      bus.emit(x)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(div.of(sentinel, div of "x", span of "s", div of "e"))
    }
  }

  it("child <-- takes back a node placed again where it was when it renders it again") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[HtmlElement]
    val host = div(child <-- bus.events)
    mount(host)

    withClue("the inserter renders e, then host takes e in place:") {
      bus.emit(e)
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, div of "e"))
    }

    withClue("the inserter renders e again, taking it back without re-mounting it:") {
      bus.emit(e)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div of "e"))
    }

    withClue("the inserter renders x in place of e, which is its own again:") {
      bus.emit(x)
      tracker.assertEvents(
        _.unmounted("e"),
        _.mounted("x")
      ).clear()
      expectNode(div.of(sentinel, div of "x"))
    }
  }

  it("REFERENCE: child <-- takes back a node moved after its sibling when it renders it again") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[HtmlElement]
    val host = div(child <-- bus.events, span("s"))
    mount(host)

    withClue("the inserter renders e, then host takes e:") {
      bus.emit(e)
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, span of "s", div of "e"))
    }

    withClue("the inserter renders e again, taking it back without re-mounting it:") {
      bus.emit(e)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, div of "e", span of "s"))
    }

    withClue("the inserter renders x in place of e, which is its own again:") {
      bus.emit(x)
      tracker.assertEvents(
        _.unmounted("e"),
        _.mounted("x")
      ).clear()
      expectNode(div.of(sentinel, div of "x", span of "s"))
    }
  }

  it("a dynamic inserter moving into a list leaves behind a node placed again where it was") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[HtmlElement]
    val dyn = child <-- bus.events
    val items = Var[List[Inserter]](Nil)
    val host = div(dyn)
    val other = div(children <-- items.signal)
    mount(div(host, other))

    withClue("dyn renders e, then host takes e in place:") {
      bus.emit(e)
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(div.of(sentinel, div of "e"), div.of(sentinel, sentinel)))
    }

    withClue("the list takes dyn, which moves there without e:") {
      items.set(List(dyn))
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of(div of "e"), div.of(sentinel, sentinel, sentinel, sentinel)))
    }

    withClue("dyn renders x in the list, and e stays in host:") {
      bus.emit(x)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(div.of(div.of(div of "e"), div.of(sentinel, sentinel, div of "x", sentinel, sentinel)))
    }
  }

  it("REFERENCE: a dynamic inserter moving into a list leaves behind a node moved after its sibling") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[HtmlElement]
    val dyn = child <-- bus.events
    val items = Var[List[Inserter]](Nil)
    val host = div(dyn, span("s"))
    val other = div(children <-- items.signal)
    mount(div(host, other))

    withClue("dyn renders e, then host takes e:") {
      bus.emit(e)
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(div.of(sentinel, span of "s", div of "e"), div.of(sentinel, sentinel)))
    }

    withClue("the list takes dyn, which moves there without e:") {
      items.set(List(dyn))
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of(span of "s", div of "e"), div.of(sentinel, sentinel, sentinel, sentinel)))
    }

    withClue("dyn renders x in the list, and e stays in host:") {
      bus.emit(x)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(div.of(div.of(span of "s", div of "e"), div.of(sentinel, sentinel, div of "x", sentinel, sentinel)))
    }
  }

  // -- onMountInsert --

  it("onMountInsert's next inserter doesn't take over a node placed again where it was") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val bus = new EventBus[String]
    var current: Inserter = e
    val host = div(onMountInsert(_ => current))
    mount(host)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("host takes e in place, then unmounts:") {
      host.amend(e)
      unmount()
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(host.ref, div.of(sentinel, div of "e"))
    }

    withClue("host remounts with a new inserter: e mounts with host, the inserter renders nothing:") {
      current = child <-- bus.events.map(tracker.createDiv(_))
      mount(host)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, div of "e"))
    }

    withClue("the new inserter renders a, and e stays in host:") {
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", div of "e"))
    }
  }

  it("REFERENCE: onMountInsert's next inserter doesn't take over a node moved after its sibling") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val bus = new EventBus[String]
    var current: Inserter = e
    val host = div(onMountInsert(_ => current), span("s"))
    mount(host)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("host takes e, then unmounts:") {
      host.amend(e)
      unmount()
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(host.ref, div.of(sentinel, span of "s", div of "e"))
    }

    withClue("host remounts with a new inserter: e mounts with host, the inserter renders nothing:") {
      current = child <-- bus.events.map(tracker.createDiv(_))
      mount(host)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of(sentinel, sentinel, span of "s", div of "e"))
    }

    withClue("the new inserter renders a, and e stays in host:") {
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", span of "s", div of "e"))
    }
  }

  it("onMountInsert's next static list doesn't take over a node placed again where it was") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    val y = tracker.createDiv("y")
    tracker.clear()
    var current: Inserter = e
    val host = div(onMountInsert(_ => current))
    mount(host)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("host takes e in place, then unmounts:") {
      host.amend(e)
      unmount()
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(host.ref, div.of(sentinel, div of "e"))
    }

    withClue("host remounts with a static list: it ends before e, which mounts with host:") {
      current = List(x, y)
      mount(host)
      tracker.assertEvents(
        _.mounted("x"),
        _.mounted("y"),
        _.mounted("e")
      ).clear()
      expectNode(div.of(sentinel, div of "x", div of "y", sentinel, div of "e"))
    }
  }

  it("REFERENCE: onMountInsert's next static list doesn't take over a node moved after its sibling") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    val y = tracker.createDiv("y")
    tracker.clear()
    var current: Inserter = e
    val host = div(onMountInsert(_ => current), span("s"))
    mount(host)
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("host takes e, then unmounts:") {
      host.amend(e)
      unmount()
      tracker.assertEvents(_.unmounted("e")).clear()
      expectNode(host.ref, div.of(sentinel, span of "s", div of "e"))
    }

    withClue("host remounts with a static list: it ends before s, and e mounts with host:") {
      current = List(x, y)
      mount(host)
      tracker.assertEvents(
        _.mounted("x"),
        _.mounted("y"),
        _.mounted("e")
      ).clear()
      expectNode(div.of(sentinel, div of "x", div of "y", sentinel, span of "s", div of "e"))
    }
  }

  it("onMountInsert's next inserter doesn't take over a dynamic inserter placed again where it was") {
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val bus2 = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    var current: Inserter = dyn
    val host = div(onMountInsert(_ => current))
    mount(host)

    withClue("dyn renders a, then host takes dyn in place, then unmounts:") {
      bus.emit("a")
      host.amend(dyn)
      unmount()
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.unmounted("a")
      ).clear()
      expectNode(host.ref, div.of(sentinel, sentinel, div of "a"))
    }

    withClue("host remounts with a new inserter: dyn keeps a, which mounts with host:") {
      current = child <-- bus2.events.map(tracker.createDiv(_))
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, div of "a"))
    }

    withClue("each inserter renders into its own place:") {
      bus2.emit("b")
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.mounted("b"),
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "b", sentinel, div of "c"))
    }
  }

  it("REFERENCE: onMountInsert's next inserter doesn't take over a dynamic inserter moved after its sibling") {
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val bus2 = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    var current: Inserter = dyn
    val host = div(onMountInsert(_ => current), span("s"))
    mount(host)

    withClue("dyn renders a, then host takes dyn, then unmounts:") {
      bus.emit("a")
      host.amend(dyn)
      unmount()
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.unmounted("a")
      ).clear()
      expectNode(host.ref, div.of(sentinel, span of "s", sentinel, div of "a"))
    }

    withClue("host remounts with a new inserter: dyn keeps a, which mounts with host:") {
      current = child <-- bus2.events.map(tracker.createDiv(_))
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of(sentinel, sentinel, span of "s", sentinel, div of "a"))
    }

    withClue("each inserter renders into its own place:") {
      bus2.emit("b")
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.mounted("b"),
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "b", span of "s", sentinel, div of "c"))
    }
  }

  it("onMountInsert's next static content doesn't replace a dynamic inserter placed again where it was") {
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    var current: Inserter = dyn
    val host = div(onMountInsert(_ => current))
    mount(host)

    withClue("dyn renders a, then host takes dyn in place, then unmounts:") {
      bus.emit("a")
      host.amend(dyn)
      unmount()
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.unmounted("a")
      ).clear()
    }

    withClue("host remounts with static x: x is placed, dyn stays with a:") {
      current = tracker.createDiv("x")
      mount(host)
      tracker.assertEvents(
        _.elementCreated("x"),
        _.mounted("x"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, div of "x", sentinel, div of "a"))
    }

    withClue("dyn still renders in host:") {
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(sentinel, div of "x", sentinel, div of "c"))
    }
  }

  it("REFERENCE: onMountInsert's next static content doesn't replace a dynamic inserter moved after its sibling") {
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    var current: Inserter = dyn
    val host = div(onMountInsert(_ => current), span("s"))
    mount(host)

    withClue("dyn renders a, then host takes dyn, then unmounts:") {
      bus.emit("a")
      host.amend(dyn)
      unmount()
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.unmounted("a")
      ).clear()
    }

    withClue("host remounts with static x: x is placed, dyn stays with a:") {
      current = tracker.createDiv("x")
      mount(host)
      tracker.assertEvents(
        _.elementCreated("x"),
        _.mounted("x"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, div of "x", span of "s", sentinel, div of "a"))
    }

    withClue("dyn still renders in host:") {
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(sentinel, div of "x", span of "s", sentinel, div of "c"))
    }
  }

  it("on an async web component, onMountInsert doesn't park or replace a dynamic inserter placed again where it was") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    var current: Inserter = dyn
    val host = gate.tag(onMountInsert(_ => current))

    withClue("host mounts and becomes ready, dyn renders a, then host takes dyn in place, then unmounts:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      host.amend(dyn)
      unmount()
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.unmounted("a")
      ).clear()
    }

    withClue("host remounts, not ready yet: dyn is host's, so it isn't parked, and a mounts:") {
      current = tracker.createDiv("x")
      tracker.clear()
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("dyn renders while host isn't ready:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
    }

    withClue("host becomes ready: x is placed, dyn stays with b:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(gate.tag.of(sentinel, div of "x", sentinel, div of "b"))
    }
  }

  it("REFERENCE: on an async web component, onMountInsert doesn't park or replace a dynamic inserter moved after its sibling") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    var current: Inserter = dyn
    val host = gate.tag(onMountInsert(_ => current), span("s"))

    withClue("host mounts and becomes ready, dyn renders a, then host takes dyn, then unmounts:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      host.amend(dyn)
      unmount()
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.unmounted("a")
      ).clear()
    }

    withClue("host remounts, not ready yet: dyn is host's, so it isn't parked, and a mounts:") {
      current = tracker.createDiv("x")
      tracker.clear()
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(gate.tag.of(sentinel, span of "s", sentinel, div of "a"))
    }

    withClue("dyn renders while host isn't ready:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
    }

    withClue("host becomes ready: x is placed, dyn stays with b:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(gate.tag.of(sentinel, div of "x", span of "s", sentinel, div of "b"))
    }
  }

  it("on an async web component, a parked node placed again where it was while waiting is left alone when ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    var current: Inserter = e
    val host = gate.tag(onMountInsert(_ => current))

    withClue("host mounts and becomes ready with e, then unmounts:") {
      mount(host)
      gate.makeReady(host)
      unmount()
      tracker.assertEvents(
        _.mounted("e"),
        _.unmounted("e")
      ).clear()
    }

    withClue("host remounts, not ready yet: e is parked, so it doesn't mount:") {
      current = x
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, div of "e"))
    }

    withClue("host takes e in place while waiting: e mounts with host:") {
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(gate.tag.of(sentinel, div of "e"))
    }

    withClue("host becomes ready: x is placed, and e stays in host:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(gate.tag.of(sentinel, div of "x", div of "e"))
    }
  }

  it("REFERENCE: on an async web component, a parked node moved after its sibling while waiting is left alone when ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    var current: Inserter = e
    val host = gate.tag(onMountInsert(_ => current), span("s"))

    withClue("host mounts and becomes ready with e, then unmounts:") {
      mount(host)
      gate.makeReady(host)
      unmount()
      tracker.assertEvents(
        _.mounted("e"),
        _.unmounted("e")
      ).clear()
    }

    withClue("host remounts, not ready yet: e is parked, so it doesn't mount:") {
      current = x
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, div of "e", span of "s"))
    }

    withClue("host takes e while waiting: e mounts with host:") {
      host.amend(e)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(gate.tag.of(sentinel, span of "s", div of "e"))
    }

    withClue("host becomes ready: x is placed, and e stays in host:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(gate.tag.of(sentinel, div of "x", span of "s", div of "e"))
    }
  }
}
