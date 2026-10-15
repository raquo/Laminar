package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.Inserter
import com.raquo.laminar.nodes.Slot
import com.raquo.laminar.utils.UnitSpec
import org.scalajs.dom

/** A dynamic inserter is one thing, like an element: a slotted view of it, or rendering it with
  * `onMountInsert`, does not create a second live copy. Placing it again moves it.
  *
  * The inserters here render from an `EventStream`, which has no current value, so a rebuilt
  * inserter would show no content until the next event, instead of keeping its current content.
  */
class InserterIdentitySpec extends UnitSpec {

  // -- A list re-emits the same dynamic inserter --

  it("REFERENCE: a list that re-emits the same dynamic inserter keeps it, with its content") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val listBus = new EventBus[Unit]
    mount(div(children <-- listBus.events.map(_ => List[Inserter](dyn))))

    withClue("the list places dyn, then dyn renders a:") {
      listBus.emit(())
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", sentinel, sentinel))
    }

    withClue("the list re-emits dyn: a stays, without re-mounting:") {
      listBus.emit(())
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, div of "a", sentinel, sentinel))
    }
  }

  it("a list that re-emits a new slotted view of the same dynamic inserter keeps it, with its content") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val slotted = Var(true)
    val listBus = new EventBus[Unit]
    mount(div(children <-- listBus.events.map { _ =>
      if (slotted.now()) new Slot("p")(dyn).toList else List[Inserter](dyn)
    }))

    withClue("the list places a slotted view of dyn, then dyn renders a:") {
      listBus.emit(())
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div.of("a", slot is "p"), sentinel, sentinel))
    }

    withClue("the list re-emits a new slotted view of dyn: a stays, without re-mounting:") {
      listBus.emit(())
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, div.of("a", slot is "p"), sentinel, sentinel))
    }

    withClue("dyn is still live: it replaces a with b, slotting it:") {
      contentBus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div.of("b", slot is "p"), sentinel, sentinel))
    }

    withClue("the list emits plain dyn: b stays, unslotted, without re-mounting:") {
      slotted.set(false)
      listBus.emit(())
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, div of "b", sentinel, sentinel))
      dom.document.querySelector("[slot]") shouldBe null
    }

    withClue("dyn renders c unslotted too:") {
      contentBus.emit("c")
      tracker.assertEvents(
        _.elementCreated("c"),
        _.unmounted("b"),
        _.mounted("c")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "c", sentinel, sentinel))
      dom.document.querySelector("[slot]") shouldBe null
    }
  }

  // -- An inserter placed in two elements --

  it("REFERENCE: placing an element's slotted view in another element moves the element") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val h1 = div("h1", e)
    val h2 = div("h2")
    mount(div(h1, h2))
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("h2 takes e's slotted view: e moves and is slotted, without re-mounting:") {
      h2.amend(new Slot("p")(e): _*)
      tracker.assertNoEvents.clear()
      expectNode(div.of(div of "h1", div.of("h2", div.of("e", slot is "p"))))
    }

    withClue("h1 takes e back: e moves and is unslotted, without re-mounting:") {
      h1.amend(e)
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of("h1", div of "e"), div of "h2"))
      e.ref.getAttribute("slot") shouldBe null
    }
  }

  it("placing a dynamic inserter's slotted view in another element moves the inserter, like an element") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val h1 = div("h1", dyn)
    val h2 = div("h2")
    val showH2 = Var(true)
    mount(div(h1, child.maybe <-- showH2.signal.map(if (_) Some(h2) else None)))

    withClue("dyn renders a in h1:") {
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(div.of("h1", sentinel, div of "a"), sentinel, div of "h2"))
    }

    withClue("h2 takes dyn's slotted view: dyn moves with a, slotting it, without re-mounting:") {
      h2.amend(new Slot("p")(dyn): _*)
      tracker.assertNoEvents.clear()
      expectNode(div.of(div of "h1", sentinel, div.of("h2", sentinel, div.of("a", slot is "p"))))
    }

    withClue("dyn is live in h2 only, and slots its new content:") {
      contentBus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(div of "h1", sentinel, div.of("h2", sentinel, div.of("b", slot is "p"))))
    }

    withClue("h2 unmounts, taking dyn with it, so nothing renders b's successor in h1:") {
      showH2.set(false)
      tracker.assertEvents(_.unmounted("b")).clear()
      contentBus.emit("c")
      tracker.assertNoEvents.clear()
      expectNode(div.of(div of "h1", sentinel, emptyCommentNode))
    }
  }

  // -- onMountInsert renders a dynamic inserter that is then placed elsewhere --

  it("REFERENCE: an element rendered by onMountInsert and then placed in another element moves") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val h1 = div("h1", onMountInsert(_ => e))
    val h2 = div("h2")
    mount(div(h1, h2))
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("h2 takes e: e moves, without re-mounting:") {
      h2.amend(e)
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of("h1", sentinel), div.of("h2", div of "e")))
    }
  }

  it("a dynamic inserter rendered by onMountInsert and then placed in another element moves, like an element") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val h1 = div("h1", onMountInsert(_ => dyn))
    val h2 = div("h2")
    val showH2 = Var(true)
    mount(div(h1, child.maybe <-- showH2.signal.map(if (_) Some(h2) else None)))

    withClue("dyn renders a in h1:") {
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(div.of("h1", sentinel, sentinel, div of "a"), sentinel, div of "h2"))
    }

    withClue("h2 takes dyn: dyn moves with a, without re-mounting:") {
      h2.amend(dyn)
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of("h1", sentinel), sentinel, div.of("h2", sentinel, div of "a")))
    }

    withClue("dyn is live in h2 only:") {
      contentBus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of(div.of("h1", sentinel), sentinel, div.of("h2", sentinel, div of "b")))
    }

    withClue("h2 unmounts, taking dyn with it, so nothing renders b's successor in h1:") {
      showH2.set(false)
      tracker.assertEvents(_.unmounted("b")).clear()
      contentBus.emit("c")
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of("h1", sentinel), sentinel, emptyCommentNode))
    }
  }

  // -- onMountInsert takes a dynamic inserter that lives elsewhere --

  it("REFERENCE: onMountInsert takes an element from another element") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    tracker.clear()
    val h1 = div("h1", onMountInsert(_ => e))
    val h2 = div("h2", e)
    val showH1 = Var(false)
    mount(div(h2, child.maybe <-- showH1.signal.map(if (_) Some(h1) else None)))
    tracker.assertEvents(_.mounted("e")).clear()

    withClue("h1 mounts, and its onMountInsert takes e, without re-mounting it:") {
      showH1.set(true)
      tracker.assertNoEvents.clear()
      expectNode(h1.ref, div.of("h1", sentinel, div of "e"))
      expectNode(h2.ref, div of "h2")
    }
  }

  it("onMountInsert takes a dynamic inserter from another element, with its content, like an element") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val h1 = div("h1", onMountInsert(_ => dyn))
    val h2 = div("h2", dyn)
    val showH1 = Var(false)
    mount(div(h2, child.maybe <-- showH1.signal.map(if (_) Some(h1) else None)))

    withClue("dyn renders a in h2:") {
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(h2.ref, div.of("h2", sentinel, div of "a"))
    }

    withClue("h1 mounts, and its onMountInsert takes dyn with a, without re-mounting it:") {
      showH1.set(true)
      tracker.assertNoEvents.clear()
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, div of "a"))
      expectNode(h2.ref, div of "h2")
    }

    withClue("dyn is live in h1 only:") {
      contentBus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, div of "b"))
      expectNode(h2.ref, div of "h2")
    }

    withClue("h1 remounts: dyn keeps b, as if it had always been in h1:") {
      showH1.set(false)
      tracker.assertEvents(_.unmounted("b")).clear()
      showH1.set(true)
      tracker.assertEvents(_.mounted("b")).clear()
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, div of "b"))
    }
  }

  it("a dynamic inserter moves between two onMountInsert spots, with its content") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val h1 = div("h1", onMountInsert(_ => dyn))
    val h2 = div("h2", onMountInsert(_ => dyn))
    val showH1 = Var(true)
    val showH2 = Var(false)
    mount(div(
      child.maybe <-- showH1.signal.map(if (_) Some(h1) else None),
      child.maybe <-- showH2.signal.map(if (_) Some(h2) else None)
    ))

    withClue("dyn renders a in h1:") {
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, div of "a"))
    }

    withClue("h2 mounts and takes dyn with a, without re-mounting it:") {
      showH2.set(true)
      tracker.assertNoEvents.clear()
      expectNode(h1.ref, div.of("h1", sentinel))
      expectNode(h2.ref, div.of("h2", sentinel, sentinel, div of "a"))
    }

    withClue("dyn is live in h2 only:") {
      contentBus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(h1.ref, div.of("h1", sentinel))
      expectNode(h2.ref, div.of("h2", sentinel, sentinel, div of "b"))
    }

    withClue("h1 remounts and takes dyn back, with b, without re-mounting it:") {
      showH1.set(false)
      showH1.set(true)
      tracker.assertNoEvents.clear()
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, div of "b"))
      expectNode(h2.ref, div.of("h2", sentinel))
    }
  }

  it("onMountInsert takes a dynamic inserter out of its own previous content, with its content") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val useList = Var(true)
    val h1 = div("h1", onMountInsert { _ =>
      if (useList.now()) children <-- Val(List[Inserter](dyn)) else dyn
    })
    val showH1 = Var(true)
    mount(div(child.maybe <-- showH1.signal.map(if (_) Some(h1) else None)))

    withClue("the list renders dyn, which renders a:") {
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, sentinel, div of "a", sentinel, sentinel))
    }

    withClue("h1 remounts with dyn itself: dyn leaves the list with a, which mounts once:") {
      showH1.set(false)
      tracker.assertEvents(_.unmounted("a")).clear()
      useList.set(false)
      showH1.set(true)
      tracker.assertEvents(_.mounted("a")).clear()
      // #Note: dyn keeps its trailing sentinel from its time as a list item (see `NestedGroup.moveTo`).
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, div of "a", sentinel))
    }

    withClue("dyn is live in h1:") {
      contentBus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(h1.ref, div.of("h1", sentinel, sentinel, div of "b", sentinel))
    }
  }

  // -- onMountInsert renders a dynamic inserter that already sits in its spot --

  it("onMountInsert that renders the same dynamic inserter in a different slot re-slots its content") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val contentBus = new EventBus[HtmlElement]
    val dyn = child <-- contentBus.events
    var maybeSlot: Option[Slot] = Some(new Slot("prefix"))
    val host = div(onMountInsert(_ => maybeSlot.fold(dyn)(_(dyn).head)))

    withClue("dyn renders a in the prefix slot:") {
      mount(host)
      contentBus.emit(a)
      tracker.assertEvents(_.mounted("a")).clear()
      a.ref.getAttribute("slot") shouldBe "prefix"
      expectNode(div.of(sentinel, sentinel, span.of("a", slot is "prefix")))
    }

    withClue("remounting without a Slot takes a out of the slot, without re-rendering it:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      maybeSlot = None
      mount(host)
      tracker.assertEvents(_.mounted("a")).clear()
      a.ref.getAttribute("slot") shouldBe null
      expectNode(div.of(sentinel, sentinel, span.of("a")))
    }

    withClue("dyn's next content goes in no slot either:") {
      contentBus.emit(b)
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      b.ref.getAttribute("slot") shouldBe null
      expectNode(div.of(sentinel, sentinel, span.of("b")))
    }

    withClue("remounting into a different Slot moves b into that slot:") {
      unmount()
      tracker.assertEvents(_.unmounted("b")).clear()
      maybeSlot = Some(new Slot("suffix"))
      mount(host)
      tracker.assertEvents(_.mounted("b")).clear()
      b.ref.getAttribute("slot") shouldBe "suffix"
      expectNode(div.of(sentinel, sentinel, span.of("b", slot is "suffix")))
    }
  }

  it("onMountInsert that renders the same dynamic inserter again leaves its nodes alone in the DOM") {
    // Re-inserting a node where it already is still counts as a DOM change (e.g. web components
    // get disconnected / connected callbacks), so a remount must not re-insert anything.
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    tracker.clear()
    val contentBus = new EventBus[HtmlElement]
    val dyn = child <-- contentBus.events
    val h1 = div("h1", onMountInsert(_ => dyn))

    // Records every DOM insertion / removal under `h1`, including moves (a removal + an insertion).
    val observer = new dom.MutationObserver((_, _) => ())
    observer.observe(h1.ref, new dom.MutationObserverInit { childList = true })
    def takeMutatedNodes(): List[String] = {
      observer.takeRecords().toList.flatMap { record =>
        record.removedNodes.toList.map(n => s"removed:${n.textContent}") ++
          record.addedNodes.toList.map(n => s"added:${n.textContent}")
      }
    }

    withClue("h1 mounts, its onMountInsert renders dyn, and dyn renders a:") {
      mount(h1)
      contentBus.emit(a)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of("h1", sentinel, sentinel, span of "a"))
      assert(takeMutatedNodes() == List(
        "added:", // dyn's sentinel
        "added:a"
      ))
    }

    withClue("h1 remounts, and its onMountInsert renders dyn again: nothing in h1 is re-inserted:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      mount(h1)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of("h1", sentinel, sentinel, span of "a"))
      assert(takeMutatedNodes() == Nil)
    }

    observer.disconnect()
  }

  it("REFERENCE: onMountInsert takes an element that already sits where it inserts") {
    val tracker = createEventTracker()
    val e = tracker.createDiv("e")
    val x = tracker.createDiv("x")
    tracker.clear()
    var current: Inserter = e
    val h1 = div("h1", onMountInsert(_ => current))
    h1.amend(e) // right after onMountInsert's sentinel, but placed by h1, not by onMountInsert

    withClue("h1 mounts, and its onMountInsert takes e:") {
      mount(h1)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(div.of("h1", sentinel, div of "e"))
    }

    withClue("h1 remounts, and its onMountInsert replaces e with x:") {
      unmount()
      tracker.assertEvents(_.unmounted("e")).clear()
      current = x
      mount(h1)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(div.of("h1", sentinel, div of "x"))
    }
  }

  it("onMountInsert takes a dynamic inserter that already sits where it inserts, like an element") {
    val tracker = createEventTracker()
    val x = tracker.createDiv("x")
    tracker.clear()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    var current: Inserter = dyn
    val h1 = div("h1", onMountInsert(_ => current))
    h1.amend(dyn) // right after onMountInsert's sentinel, but placed by h1, not by onMountInsert

    withClue("h1 mounts, its onMountInsert takes dyn, and dyn renders a:") {
      mount(h1)
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "a"))
    }

    withClue("h1 remounts, and its onMountInsert replaces dyn (with a) with x:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      current = x
      mount(h1)
      tracker.assertEvents(_.mounted("x")).clear()
      expectNode(div.of("h1", sentinel, div of "x"))
    }

    withClue("dyn no longer lives in h1:") {
      contentBus.emit("b")
      tracker.assertNoEvents.clear()
      expectNode(div.of("h1", sentinel, div of "x"))
    }
  }

  it("onMountInsert takes a dynamic inserter that already sits where it inserts, with the content it took from the spot") {
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    tracker.clear()
    val contentBus = new EventBus[HtmlElement]
    val dyn = child <-- contentBus.events
    var current: Inserter = a
    val h1 = div("h1", onMountInsert(_ => current))

    withClue("h1 mounts, and its onMountInsert renders a:") {
      mount(h1)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of("h1", sentinel, div of "a"))
    }

    withClue("dyn, placed right after onMountInsert's a, takes a from it:") {
      h1.amend(dyn)
      contentBus.emit(a)
      tracker.assertNoEvents.clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "a"))
    }

    withClue("h1 remounts, and its onMountInsert takes dyn, which keeps a:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      current = dyn
      mount(h1)
      tracker.assertEvents(_.mounted("a")).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "a"))
    }

    withClue("dyn is live in onMountInsert's spot:") {
      val b = tracker.createDiv("b")
      tracker.clear()
      contentBus.emit(b)
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "b"))
    }
  }

  // -- A dynamic inserter leaves an onMountInsert spot --

  it("a dynamic inserter taken out of an unmounted onMountInsert drops stale content before it can mount") {
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    tracker.clear()
    val content = Var[HtmlElement](a)
    val dyn = child <-- content.signal
    val h1 = div("h1", onMountInsert(_ => dyn))
    val h2 = div("h2")
    val showH1 = Var(true)
    mount(div(child.maybe <-- showH1.signal.map(if (_) Some(h1) else None), h2))
    tracker.assertEvents(_.mounted("a")).clear()

    withClue("h1 unmounts, then dyn's content changes while inactive:") {
      showH1.set(false)
      tracker.assertEvents(_.unmounted("a")).clear()
      content.set(b)
      tracker.assertNoEvents.clear()
    }

    withClue("h2 takes dyn: dyn renders b before mounting, so a never mounts:") {
      h2.amend(dyn)
      tracker.assertEvents(_.mounted("b")).clear()
      expectNode(h1.ref, div.of("h1", sentinel))
      expectNode(h2.ref, div.of("h2", sentinel, div of "b"))
    }
  }

  it("a dynamic inserter that onMountInsert replaced with another inserter no longer lives there") {
    val tracker = createEventTracker()
    val contentBus = new EventBus[String]
    val dyn = child <-- contentBus.events.map(id => tracker.createDiv(id))
    val e = tracker.createDiv("e")
    tracker.clear()
    val useDyn = Var(true)
    val h1 = div("h1", onMountInsert(_ => if (useDyn.now()) dyn else e))
    val h2 = div("h2")
    val showH1 = Var(true)
    mount(div(child.maybe <-- showH1.signal.map(if (_) Some(h1) else None), h2))

    withClue("dyn renders a in h1:") {
      contentBus.emit("a")
      tracker.assertEvents(
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("h1 remounts with e instead of dyn: e replaces a:") {
      showH1.set(false)
      tracker.assertEvents(_.unmounted("a")).clear()
      useDyn.set(false)
      showH1.set(true)
      tracker.assertEvents(_.mounted("e")).clear()
      expectNode(h1.ref, div.of("h1", sentinel, div of "e"))
    }

    withClue("h2 takes dyn: dyn starts afresh in h2, and e stays in h1:") {
      h2.amend(dyn)
      tracker.assertNoEvents.clear()
      expectNode(h1.ref, div.of("h1", sentinel, div of "e"))
      expectNode(h2.ref, div.of("h2", sentinel))
    }

    withClue("dyn renders b in h2:") {
      contentBus.emit("b")
      tracker.assertEvents(
        _.elementCreated("b"),
        _.mounted("b")
      ).clear()
      expectNode(h1.ref, div.of("h1", sentinel, div of "e"))
      expectNode(h2.ref, div.of("h2", sentinel, div of "b"))
    }
  }

  // -- Two dynamic inserters take turns in an onMountInsert spot --

  it("dynamic inserters that take turns in onMountInsert each take over the other's content") {
    // Coming into the spot, each one takes over its current content, like a fresh inserter
    // would (see InserterTakeoverSpec), and the one going out no longer lives there.
    val tracker = createEventTracker()
    val busA = new EventBus[String]
    val busB = new EventBus[String]
    val dynA = child <-- busA.events.map(id => tracker.createDiv(id))
    val dynB = child <-- busB.events.map(id => tracker.createDiv(id))
    var current: Inserter = dynA
    val h1 = div("h1", onMountInsert(_ => current))

    withClue("h1 mounts with dynA, and dynA renders a1:") {
      mount(h1)
      busA.emit("a1")
      tracker.assertEvents(
        _.elementCreated("a1"),
        _.mounted("a1")
      ).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "a1"))
    }

    withClue("h1 remounts with dynB, which takes over a1:") {
      unmount()
      tracker.assertEvents(_.unmounted("a1")).clear()
      current = dynB
      mount(h1)
      tracker.assertEvents(_.mounted("a1")).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "a1"))
    }

    withClue("dynA no longer lives in h1:") {
      busA.emit("a2")
      tracker.assertNoEvents.clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "a1"))
    }

    withClue("dynB renders b1 in place of a1:") {
      busB.emit("b1")
      tracker.assertEvents(
        _.elementCreated("b1"),
        _.unmounted("a1"),
        _.mounted("b1")
      ).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "b1"))
    }

    withClue("h1 remounts with dynA, which takes over b1:") {
      unmount()
      tracker.assertEvents(_.unmounted("b1")).clear()
      current = dynA
      mount(h1)
      tracker.assertEvents(_.mounted("b1")).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "b1"))
    }

    withClue("dynB no longer lives in h1:") {
      busB.emit("b2")
      tracker.assertNoEvents.clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "b1"))
    }

    withClue("dynA renders a3 in place of b1:") {
      busA.emit("a3")
      tracker.assertEvents(
        _.elementCreated("a3"),
        _.unmounted("b1"),
        _.mounted("a3")
      ).clear()
      expectNode(div.of("h1", sentinel, sentinel, div of "a3"))
    }
  }
}
