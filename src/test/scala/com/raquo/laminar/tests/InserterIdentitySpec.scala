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

  // Pending fix 2 in ISSUES-B-inserter-identity.md: `onMountInsert` renders a dynamic inserter
  // without recording it as placed, so placing it elsewhere starts a second live copy.
  ignore("a dynamic inserter rendered by onMountInsert and then placed in another element moves, like an element") {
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
      expectNode(div.of(div.of("h1", sentinel, div of "a"), sentinel, div of "h2"))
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
}
