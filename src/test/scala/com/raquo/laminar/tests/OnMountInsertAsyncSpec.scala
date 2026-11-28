package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.ReadinessGate
import com.raquo.laminar.inserters.{CollectionCommand, Inserter}
import com.raquo.laminar.nodes.{ReactiveElement, Slot}
import com.raquo.laminar.utils.UnitSpec

/** `onMountInsert` on web components whose readiness is async: its callback runs only once the
  * element is ready, so on remount, the previous mount's content waits for it. It stays in the
  * DOM, but is parked: it doesn't mount, and nothing in it runs, until the callback has run.
  * Then, the same events happen, in the same order, as with sync readiness on remount.
  */
class OnMountInsertAsyncSpec extends UnitSpec {

  // -- A new inserter on every mount --

  it("a new inserter on every mount takes over the previous one's content when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val host = gate.tag(onMountInsert(_ => child <-- bus.events.map(tracker.createDiv(_))))

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host unmounts:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
    }

    withClue("host remounts, not ready yet: a stays, but doesn't mount:") {
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("an event before host is ready: the previous mount's inserter doesn't render it:") {
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host becomes ready: the new inserter takes over a, which mounts, as with sync readiness:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("the new inserter renders c in place of a:") {
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "c"))
    }
  }

  it("REFERENCE: with sync readiness, a new inserter on every mount takes over the previous one's content") {
    // Same as above, with a plain element: the callback runs on mount, so there is no wait.
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val host = div(onMountInsert(_ => child <-- bus.events.map(tracker.createDiv(_))))

    withClue("host mounts, and its inserter renders a:") {
      mount(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "a"))
    }

    withClue("host remounts: the new inserter takes over a:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of(sentinel, sentinel, div of "a"))
    }

    withClue("the new inserter renders b in place of a:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "b"))
    }
  }

  it("the previous mount's inserter doesn't run with that mount's dead owner before the element is ready") {
    // An inserter can use its mount's owner, e.g. to bind something for that mount only. Once
    // that mount is over, the owner is dead, and using it fails.
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val host = gate.tag(onMountInsert { ctx =>
      tracker.logRaw("callback")
      child <-- bus.events.map { id =>
        Val(id).foreach(value => tracker.logRaw(s"bound:$value"))(ctx.owner)
        tracker.createDiv(id)
      }
    })

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.rawEvent("bound:a"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts, and an event comes before it's ready: nothing uses the dead owner:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host becomes ready: the callback runs, and a mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.mounted("a")
      ).clear()
    }

    withClue("the new inserter uses the new mount's owner:") {
      bus.emit("c")
      tracker.assertEvents(
        _.rawEvent("bound:c"),
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "c"))
    }
  }

  it("the retained content is inert while the element waits to be ready, and catches up when it's ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val label = Var("x")
    val host = gate.tag(onMountInsert { _ =>
      child <-- bus.events.map(id => tracker.createDiv(id, tracker.text(id, label.signal)))
    })

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.textUpdated("a", "x")
      ).clear()
    }

    withClue("host remounts after the label changed: a shows the label it had before:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      label.set("y")
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div.of("a", sentinel, "x")))
    }

    withClue("before host is ready, a doesn't render the label:") {
      label.set("z")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div.of("a", sentinel, "x")))
    }

    withClue("host becomes ready: the new inserter takes over a, which mounts and renders the label:") {
      gate.makeReady(host)
      tracker.assertEvents(
        _.mounted("a"),
        _.textUpdated("a", "z")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div.of("a", sentinel, "z")))
    }

    withClue("a renders the label from now on:") {
      label.set("w")
      tracker.assertEvents(_.textUpdated("a", "w")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div.of("a", sentinel, "w")))
    }
  }

  it("a parked element's event handlers don't run until the element is ready") {
    // While parked, the element is in the DOM, and the user can click it, but its Laminar
    // handlers are not bound, like for an unmounted element.
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val x = tracker.createDiv("x", onClick --> (_ => tracker.logRaw("click:x")))
    tracker.clear()
    val host = gate.tag(onMountInsert(_ => x))

    withClue("host mounts and becomes ready, and renders x, which handles clicks:") {
      mount(host)
      gate.makeReady(host)
      simulateClick(x.ref)
      tracker.assertEvents(
        _.mounted("x"),
        _.rawEvent("click:x")
      ).clear()
    }

    withClue("host remounts, not ready yet: x is in the DOM, but doesn't handle clicks:") {
      unmount()
      tracker.assertEvents(_.unmounted("x")).clear()
      mount(host)
      simulateClick(x.ref)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, div of "x"))
    }

    withClue("host becomes ready: x mounts, and handles clicks again:") {
      gate.makeReady(host)
      simulateClick(x.ref)
      tracker.assertEvents(
        _.mounted("x"),
        _.rawEvent("click:x")
      ).clear()
    }
  }

  it("a new inserter that renders from a signal takes over the content, then renders the current value") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()
    val current = Var(a)
    val host = gate.tag(onMountInsert(_ => child <-- current.signal))

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("host remounts after the value changed to b: a stays until host is ready:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      current.set(b)
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host becomes ready: the new inserter renders b in place of a, before a mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("b")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "b"))
    }
  }

  it("REFERENCE: with sync readiness, a new inserter that renders from a signal renders the current value") {
    // Same as above, with a plain element.
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()
    val current = Var(a)
    val host = div(onMountInsert(_ => child <-- current.signal))

    withClue("host mounts, and its inserter renders a:") {
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("host remounts after the value changed to b: the new inserter renders b in place of a:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      current.set(b)
      mount(host)
      tracker.assertEvents(_.mounted("b")).clear()
      expectNode(div.of(sentinel, sentinel, div of "b"))
    }
  }

  // -- The same inserter on every mount --

  it("the same inserter on every mount resumes with its content when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    val host = gate.tag(onMountInsert(_ => dyn))

    withClue("host mounts and becomes ready, and dyn renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts, not ready yet: a doesn't mount, and dyn doesn't render an event:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host becomes ready: dyn resumes, and a mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("dyn renders c in place of a:") {
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "c"))
    }
  }

  it("the same inserter that renders from a signal renders the current value when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()
    val current = Var(a)
    val dyn = child <-- current.signal
    val host = gate.tag(onMountInsert(_ => dyn))

    withClue("host mounts and becomes ready, and dyn renders a:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("host remounts after the value changed to b: a stays until host is ready:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      current.set(b)
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host becomes ready: dyn resumes, and renders b in place of a, before a mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("b")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "b"))
    }
  }

  // -- Static content --

  it("a new element on every mount: the previous one stays until the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    var numMounts = 0
    val host = gate.tag(onMountInsert { _ =>
      numMounts += 1
      tracker.createDiv(s"x$numMounts")
    })

    withClue("host mounts and becomes ready, and renders x1:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(
        _.elementCreated("x1"),
        _.mounted("x1")
      ).clear()
    }

    withClue("host remounts, not ready yet: x1 stays, but doesn't mount:") {
      unmount()
      tracker.assertEvents(_.unmounted("x1")).clear()
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, div of "x1"))
    }

    withClue("host becomes ready, and renders x2 in place of x1, which never mounted:") {
      gate.makeReady(host)
      tracker.assertEvents(
        _.elementCreated("x2"),
        _.mounted("x2")
      ).clear()
      expectNode(gate.tag.of(sentinel, div of "x2"))
    }
  }

  it("the same element on every mount mounts when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val x = tracker.createDiv("x")
    tracker.clear()
    val host = gate.tag(onMountInsert(_ => x))

    withClue("host mounts and becomes ready, and renders x:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
    }

    withClue("host remounts, not ready yet: x doesn't mount:") {
      unmount()
      tracker.assertEvents(_.unmounted("x")).clear()
      mount(host)
      tracker.assertNoEvents.clear()
    }

    withClue("host becomes ready, and renders x again, which mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(gate.tag.of(sentinel, div of "x"))
    }
  }

  it("the same elements on every mount, kept in place, mount when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()
    val host = gate.tag(onMountInsert(_ => List(a, b)))

    withClue("host mounts and becomes ready, and renders a and b:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b")
      ).clear()
    }

    withClue("host remounts, not ready yet: a and b don't mount:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
      mount(host)
      tracker.assertNoEvents.clear()
    }

    withClue("host becomes ready, and renders a and b again, which mount:") {
      gate.makeReady(host)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(gate.tag.of(sentinel, div of "a", div of "b", sentinel))
    }
  }

  it("a changed list of elements on every mount: removed ones never mount, then the rest mount when ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    val d = tracker.createDiv("d")
    tracker.clear()
    var items = List(a, b, c)
    val host = gate.tag(onMountInsert(_ => items))

    withClue("host mounts and becomes ready, and renders a, b, c:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b"),
        _.mounted("c")
      ).clear()
    }

    withClue("host remounts, for c, a, d: a, b, c stay, but don't mount:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b"),
        _.unmounted("c")
      ).clear()
      items = List(c, a, d)
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, div of "a", div of "b", div of "c", sentinel))
    }

    withClue("host becomes ready, and renders c, a, d: b never mounted, and the others mount:") {
      gate.makeReady(host)
      // #Note: unlike with sync readiness (d, a, c): a kept item that the render moves (c)
      //  mounts as it's moved, in render order with new items (d), and the rest (a) mount
      //  on un-park.
      tracker.assertEvents(
        _.mounted("c"),
        _.mounted("d"),
        _.mounted("a")
      ).clear()
      expectNode(gate.tag.of(sentinel, div of "c", div of "a", div of "d", sentinel))
    }
  }

  it("REFERENCE: with sync readiness, a changed list of elements on every mount") {
    // Same as above, with a plain element.
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    val d = tracker.createDiv("d")
    tracker.clear()
    var items = List(a, b, c)
    val host = div(onMountInsert(_ => items))

    withClue("host mounts, and renders a, b, c:") {
      mount(host)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b"),
        _.mounted("c")
      ).clear()
    }

    withClue("host remounts, and renders c, a, d: b is removed, d mounts, then a and c:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b"),
        _.unmounted("c")
      ).clear()
      items = List(c, a, d)
      mount(host)
      // #Note: new items mount first, then kept items, in the spot's subscription order.
      tracker.assertEvents(
        _.mounted("d"),
        _.mounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(sentinel, div of "c", div of "a", div of "d", sentinel))
    }
  }

  // -- Lists --

  it("a new children inserter on every mount reconciles the list it takes over when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    tracker.clear()
    val items = Var(List(a, b))
    val host = gate.tag(onMountInsert(_ => children <-- items.signal))

    withClue("host mounts and becomes ready, and its inserter renders a, b:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b")
      ).clear()
    }

    withClue("host remounts after the list changed to b, c: a, b stay, but don't mount:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
      items.set(List(b, c))
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a", div of "b", sentinel))
    }

    withClue("host becomes ready: the new inserter removes a, which never mounted, adds c, and b mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(
        _.mounted("c"),
        _.mounted("b")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "b", div of "c", sentinel))
    }

    withClue("the new inserter renders the list from now on:") {
      items.set(List(c))
      tracker.assertEvents(_.unmounted("b")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "c", sentinel))
    }
  }

  it("REFERENCE: with sync readiness, a new children inserter on every mount reconciles the list it takes over") {
    // Same as above, with a plain element.
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    tracker.clear()
    val items = Var(List(a, b))
    val host = div(onMountInsert(_ => children <-- items.signal))

    withClue("host mounts, and its inserter renders a, b:") {
      mount(host)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b")
      ).clear()
    }

    withClue("host remounts after the list changed to b, c: the new inserter removes a, adds c, and b mounts:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
      items.set(List(b, c))
      mount(host)
      tracker.assertEvents(
        _.mounted("c"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "b", div of "c", sentinel))
    }
  }

  it("a new command inserter on every mount keeps the content, and drops commands from before ready") {
    // Like a command emitted while unmounted: no inserter is running to apply it.
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[Node]]
    val host = gate.tag(onMountInsert(_ => children.command <-- bus.events))

    withClue("host mounts and becomes ready, and its inserter appends a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit(CollectionCommand.Append(a))
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("host remounts, and a command comes before it's ready: a stays, but doesn't mount:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      bus.emit(CollectionCommand.Append(b))
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a", sentinel))
    }

    withClue("host becomes ready: the new inserter keeps a, which mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a", sentinel))
    }

    withClue("the new inserter appends c:") {
      bus.emit(CollectionCommand.Append(c))
      tracker.assertEvents(_.mounted("c")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a", div of "c", sentinel))
    }
  }

  it("REFERENCE: with sync readiness, a new command inserter on every mount keeps the content") {
    // Same as above, with a plain element. The command comes while host is unmounted.
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    tracker.clear()
    val bus = new EventBus[CollectionCommand[Node]]
    val host = div(onMountInsert(_ => children.command <-- bus.events))

    withClue("host mounts, and its inserter appends a:") {
      mount(host)
      bus.emit(CollectionCommand.Append(a))
      tracker.assertEvents(_.mounted("a")).clear()
    }

    withClue("host remounts, after a command while unmounted: the new inserter keeps a, which mounts:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      bus.emit(CollectionCommand.Append(b))
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", sentinel))
    }

    withClue("the new inserter appends c:") {
      bus.emit(CollectionCommand.Append(c))
      tracker.assertEvents(_.mounted("c")).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", div of "c", sentinel))
    }
  }

  // -- Switching between static content and dynamic inserters --

  it("a new inserter takes over the previous mount's static content") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[String]
    var useInserter = false
    val host = gate.tag(onMountInsert { _ =>
      if (useInserter) child <-- bus.events.map(tracker.createDiv(_)) else x: Inserter
    })

    withClue("host mounts and becomes ready, and renders x:") {
      mount(host)
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
    }

    withClue("host remounts, not ready yet: x doesn't mount:") {
      unmount()
      tracker.assertEvents(_.unmounted("x")).clear()
      useInserter = true
      mount(host)
      tracker.assertNoEvents.clear()
    }

    withClue("host becomes ready: the inserter takes over x, which mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "x"))
    }

    withClue("the inserter renders b in place of x:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("x"),
        _.mounted("b")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "b"))
    }
  }

  it("static content replaces the previous mount's inserter, which no longer lives there") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[String]
    var useInserter = true
    val host = gate.tag(onMountInsert { _ =>
      if (useInserter) child <-- bus.events.map(tracker.createDiv(_)) else x: Inserter
    })

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts, not ready yet: a doesn't mount:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      useInserter = false
      mount(host)
      tracker.assertNoEvents.clear()
    }

    withClue("host becomes ready, and renders x in place of a, which never mounted:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(gate.tag.of(sentinel, div of "x"))
    }

    withClue("the previous inserter no longer lives there:") {
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, div of "x"))
    }
  }

  it("an inserter that lives elsewhere moves in, replacing the previous mount's inserter") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val busA = new EventBus[String]
    val busB = new EventBus[String]
    val dynB = child <-- busB.events.map(tracker.createDiv(_))
    var useDynB = false
    val host = gate.tag(onMountInsert { _ =>
      if (useDynB) dynB else child <-- busA.events.map(tracker.createDiv(_))
    })
    val h2 = div("h2", dynB)

    withClue("both mount, host becomes ready, and both inserters render:") {
      mount(div(host, h2))
      gate.makeReady(host)
      busA.emit("a")
      busB.emit("b")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a"),
        _.elementCreated("b"),
        _.mounted("b")
      ).clear()
    }

    withClue("both remount, and host isn't ready yet: only b mounts:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
      useDynB = true
      mount(div(host, h2))
      tracker.assertEvents(_.mounted("b")).clear()
    }

    withClue("host becomes ready: dynB moves in with b, replacing a, which never mounted:") {
      gate.makeReady(host)
      tracker.assertNoEvents.clear()
      expectNode(div.of(
        gate.tag.of(sentinel, sentinel, div of "b"),
        div of "h2"
      ))
    }

    withClue("dynB renders c in host, and the previous inserter no longer lives there:") {
      busA.emit("x")
      busB.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("b"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(
        gate.tag.of(sentinel, sentinel, div of "c"),
        div of "h2"
      ))
    }
  }

  // -- Unmounting and moving while waiting --

  it("unmounting before the element is ready keeps the content parked, and the callback runs on a later mount") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val host = gate.tag(onMountInsert { _ =>
      tracker.logRaw("callback")
      child <-- bus.events.map(tracker.createDiv(_))
    })

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts, and unmounts before it's ready: nothing happens:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      unmount()
      tracker.assertNoEvents.clear()
    }

    withClue("host becomes ready while unmounted: the callback doesn't run:") {
      gate.makeReady(host)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(host.ref, gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host remounts, and becomes ready: the callback runs once, and its inserter takes over a:") {
      mount(host)
      tracker.assertNoEvents.clear()
      gate.makeReady(host)
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.mounted("a")
      ).clear()
      assert(gate.numPending(host) == 0)
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("the inserter renders c in place of a:") {
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
    }
  }

  it("several remounts before the element is ready: only the last mount's callback runs, and a mounts once") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val host = gate.tag(onMountInsert { _ =>
      tracker.logRaw("callback")
      child <-- bus.events.map(tracker.createDiv(_))
    })

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts three times, staying mounted, and never ready: nothing happens:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      unmount()
      mount(host)
      unmount()
      mount(host)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      assert(gate.numPending(host) == 3)
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host becomes ready: only the last mount's callback runs, and its inserter takes over a:") {
      gate.makeReady(host)
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.mounted("a")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("the inserter renders c in place of a:") {
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "c"))
    }
  }

  it("the same inserter placed elsewhere before the element is ready mounts there, and moves back when it's ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    val host = gate.tag(onMountInsert(_ => dyn))
    val h2 = div("h2")

    withClue("both mount, host becomes ready, and dyn renders a:") {
      mount(div(host, h2))
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("both remount, and host isn't ready yet:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(div(host, h2))
      tracker.assertNoEvents.clear()
    }

    withClue("dyn is placed in h2: it moves there with a, which mounts, and runs there:") {
      h2.amend(dyn)
      tracker.assertEvents(_.mounted("a")).clear()
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(
        gate.tag.of(sentinel),
        div.of("h2", sentinel, div of "b")
      ))
    }

    withClue("host becomes ready, and renders dyn: it moves back with b:") {
      gate.makeReady(host)
      tracker.assertNoEvents.clear()
      expectNode(div.of(
        gate.tag.of(sentinel, sentinel, div of "b"),
        div of "h2"
      ))
    }

    withClue("dyn renders c in host:") {
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("b"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(
        gate.tag.of(sentinel, sentinel, div of "c"),
        div of "h2"
      ))
    }
  }

  it("the same inserter placed in a list before the element is ready mounts there") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    val host = gate.tag(onMountInsert(_ => dyn))
    val listBus = new EventBus[List[Inserter]]
    val h2 = div("h2", children <-- listBus.events)

    withClue("both mount, host becomes ready, and dyn renders a:") {
      mount(div(host, h2))
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("both remount, and host isn't ready yet:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(div(host, h2))
      tracker.assertNoEvents.clear()
    }

    withClue("dyn is placed in h2's list: it moves there with a, which mounts, and runs there:") {
      listBus.emit(List(dyn))
      tracker.assertEvents(_.mounted("a")).clear()
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(
        gate.tag.of(sentinel),
        div.of("h2", sentinel, sentinel, div of "b", sentinel, sentinel)
      ))
    }
  }

  // -- Slots --

  it("the same inserter in a different slot is re-slotted when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createSpan(_))
    var currentSlot = new Slot("prefix")
    val host = gate.tag(onMountInsert(_ => currentSlot(dyn).head))

    withClue("host mounts and becomes ready, and dyn renders a in the prefix slot:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("a", slot is "prefix")))
    }

    withClue("host remounts, for the suffix slot: a stays in the prefix slot until host is ready:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      currentSlot = new Slot("suffix")
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("a", slot is "prefix")))
    }

    withClue("host becomes ready: a moves to the suffix slot, and mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("a", slot is "suffix")))
    }

    withClue("dyn's next content goes in the suffix slot:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("b", slot is "suffix")))
    }
  }

  it("a new inserter in a different slot takes over the content into its slot") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    var slotName = "prefix"
    val host = gate.tag(onMountInsert { _ =>
      new Slot(slotName)(child <-- bus.events.map(tracker.createSpan(_))).head
    })

    withClue("host mounts and becomes ready, and its inserter renders a in the prefix slot:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("a", slot is "prefix")))
    }

    withClue("host remounts, for the suffix slot: a stays in the prefix slot until host is ready:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      slotName = "suffix"
      mount(host)
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("a", slot is "prefix")))
    }

    withClue("host becomes ready: the new inserter takes over a into the suffix slot, and a mounts:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("a", slot is "suffix")))
    }

    withClue("the new inserter renders b in the suffix slot:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, span.of("b", slot is "suffix")))
    }
  }

  // -- Unmounting, then remounting with sync readiness --

  it("unmounting before the element is ready, then remounting once it's ready, un-parks the content like sync") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val host = gate.tag(onMountInsert { _ =>
      tracker.logRaw("callback")
      child <-- bus.events.map(tracker.createDiv(_))
    })

    withClue("host mounts and becomes ready, and its inserter renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts, and unmounts before it's ready: nothing happens, a stays parked:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      unmount()
      tracker.assertNoEvents.clear()
      expectNode(host.ref, gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("host remounts, ready right away: the callback runs, then a mounts, as with sync readiness:") {
      gate.markReady(host)
      mount(host)
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.mounted("a")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "a"))
    }

    withClue("the new inserter renders b in place of a:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, div of "b"))
    }
  }

  it("REFERENCE: with sync readiness, the callback runs, then the retained content mounts") {
    // Same as the last steps above, with a plain element.
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val host = div(onMountInsert { _ =>
      tracker.logRaw("callback")
      child <-- bus.events.map(tracker.createDiv(_))
    })

    withClue("host mounts, and its inserter renders a:") {
      mount(host)
      bus.emit("a")
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts: the callback runs, then a mounts:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(host)
      tracker.assertEvents(
        _.rawEvent("callback"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "a"))
    }
  }

  // -- Moving parked content elsewhere --

  it("an inserter placed elsewhere while parked mounts there, and is left there when the element is ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val x = tracker.createDiv("x")
    tracker.clear()
    val bus = new EventBus[String]
    val dyn = child <-- bus.events.map(tracker.createDiv(_))
    var current: Inserter = dyn
    val host = gate.tag(onMountInsert(_ => current))
    val h2 = div("h2")

    withClue("both mount, host becomes ready, and dyn renders a:") {
      mount(div(host, h2))
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("both remount, for static x, and host isn't ready yet:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      current = x
      mount(div(host, h2))
      tracker.assertNoEvents.clear()
    }

    withClue("dyn is placed in h2: it moves there with a, which mounts:") {
      h2.amend(dyn)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of(
        gate.tag.of(sentinel),
        div.of("h2", sentinel, div of "a")
      ))
    }

    withClue("host becomes ready, and renders x: dyn stays in h2:") {
      gate.makeReady(host)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(div.of(
        gate.tag.of(sentinel, div of "x"),
        div.of("h2", sentinel, div of "a")
      ))
    }

    withClue("dyn renders b in h2:") {
      bus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(
        gate.tag.of(sentinel, div of "x"),
        div.of("h2", sentinel, div of "b")
      ))
    }
  }

  // -- Wrappers --

  it("a wrapper element built by the previous mount's callback stays inert while the element waits") {
    // Not just the spot's own item: nothing that the previous callback built runs before ready,
    // including inserters inside its elements.
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    var numMounts = 0
    val host = gate.tag(onMountInsert { _ =>
      numMounts += 1
      val wrapperId = s"w$numMounts"
      tracker.createDiv(wrapperId, child <-- bus.events.map { id =>
        tracker.logRaw(s"render:$id:in-$wrapperId")
        tracker.createDiv(id)
      })
    })

    withClue("host mounts and becomes ready, and w1 renders a:") {
      mount(host)
      gate.makeReady(host)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("w1"),
        _.mounted("w1"),
        _.rawEvent("render:a:in-w1"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("host remounts, and an event comes before it's ready: w1 doesn't mount, or render it:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("w1"),
        _.unmounted("a")
      ).clear()
      mount(host)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, div.of("w1", sentinel, div of "a")))
    }

    withClue("host becomes ready, and renders w2 in place of w1, which never mounted:") {
      gate.makeReady(host)
      tracker.assertEvents(
        _.elementCreated("w2"),
        _.mounted("w2")
      ).clear()
      expectNode(gate.tag.of(sentinel, div.of("w2", sentinel)))
    }

    withClue("only w2 renders c:") {
      bus.emit("c")
      tracker.assertEvents(
        _.rawEvent("render:c:in-w2"),
        _.elementCreated("c"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, div.of("w2", sentinel, div of "c")))
    }
  }

  // -- Nested web components --

  it("a nested web component mounts once its parent is ready, then waits for its own readiness") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val inner = gate.tag(onMountInsert(_ => child <-- bus.events.map(tracker.createDiv(_))))
    val outer = gate.tag(onMountInsert(_ => inner))

    withClue("outer mounts and becomes ready, then inner, and inner's inserter renders a:") {
      mount(outer)
      assert(gate.numPending(inner) == 0) // inner isn't mounted until outer is ready
      gate.makeReady(outer)
      gate.makeReady(inner)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(gate.tag.of(sentinel, gate.tag.of(sentinel, sentinel, div of "a")))
    }

    withClue("both remount: inner is parked in outer, so it doesn't mount, and neither does a:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(outer)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      assert(!ReactiveElement.isActive(inner))
      assert(gate.numPending(inner) == 0)
    }

    withClue("outer becomes ready: inner mounts, and waits for its own readiness:") {
      gate.makeReady(outer)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      assert(ReactiveElement.isActive(inner))
      assert(gate.numPending(inner) == 1)
      expectNode(gate.tag.of(sentinel, gate.tag.of(sentinel, sentinel, div of "a")))
    }

    withClue("inner becomes ready: its new inserter takes over a, which mounts:") {
      gate.makeReady(inner)
      tracker.assertEvents(_.mounted("a")).clear()
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, gate.tag.of(sentinel, sentinel, div of "c")))
    }
  }

  it("a web component replaced by its parent's onMountInsert while waiting never becomes ready") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    var inners: List[HtmlElement] = Nil
    val outer = gate.tag(onMountInsert { _ =>
      val innerId = s"inner${inners.size + 1}"
      val inner = gate.tag(onMountInsert { _ =>
        tracker.logRaw(s"callback:$innerId")
        child <-- bus.events.map(tracker.createDiv(_))
      })
      inners = inners :+ inner
      inner
    })

    withClue("outer and inner1 mount and become ready, and inner1's inserter renders a:") {
      mount(outer)
      gate.makeReady(outer)
      gate.makeReady(inners(0))
      bus.emit("a")
      tracker.assertEvents(
        _.rawEvent("callback:inner1"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("both remount: inner1 is parked in outer, so a doesn't mount:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(outer)
      tracker.assertNoEvents.clear()
      assert(!ReactiveElement.isActive(inners(0)))
    }

    withClue("outer becomes ready, and replaces inner1 with inner2, which waits:") {
      gate.makeReady(outer)
      tracker.assertNoEvents.clear()
      assert(!ReactiveElement.isActive(inners(0)))
      assert(gate.numPending(inners(0)) == 0)
      assert(gate.numPending(inners(1)) == 1)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, gate.tag.of(sentinel)))
    }

    withClue("inner2 becomes ready, and its inserter renders c:") {
      gate.makeReady(inners(1))
      bus.emit("c")
      tracker.assertEvents(
        _.rawEvent("callback:inner2"),
        _.elementCreated("c"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, gate.tag.of(sentinel, sentinel, div of "c")))
    }
  }

  it("a web component that a dynamic inserter rendered is taken over when its parent is ready, then waits") {
    val gate = new ReadinessGate
    val tracker = createEventTracker()
    val bus = new EventBus[String]
    val inner = gate.tag(onMountInsert(_ => child <-- bus.events.map(tracker.createDiv(_))))
    val outerBus = new EventBus[HtmlElement]
    val outer = gate.tag(onMountInsert(_ => child <-- outerBus.events))

    withClue("outer mounts and becomes ready, renders inner, which becomes ready and renders a:") {
      mount(outer)
      gate.makeReady(outer)
      outerBus.emit(inner)
      gate.makeReady(inner)
      bus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("both remount: inner is parked in outer, so a doesn't mount:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(outer)
      tracker.assertNoEvents.clear()
      assert(!ReactiveElement.isActive(inner))
    }

    withClue("outer becomes ready: its new inserter takes over inner, which mounts and waits:") {
      gate.makeReady(outer)
      tracker.assertNoEvents.clear()
      assert(ReactiveElement.isActive(inner))
      assert(gate.numPending(inner) == 1)
      bus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(gate.tag.of(sentinel, sentinel, gate.tag.of(sentinel, sentinel, div of "a")))
    }

    withClue("inner becomes ready: its new inserter takes over a, which mounts, then renders c:") {
      gate.makeReady(inner)
      tracker.assertEvents(_.mounted("a")).clear()
      bus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
      expectNode(gate.tag.of(sentinel, sentinel, gate.tag.of(sentinel, sentinel, div of "c")))
    }
  }
}
