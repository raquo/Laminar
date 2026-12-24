package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.Inserter
import com.raquo.laminar.nodes.{Slot, TextNode}
import com.raquo.laminar.utils.UnitSpec

import scala.collection.mutable

/** Named slots only accept elements, so every attempt to put text into a named slot is reported,
  * whether the text comes from a plain `TextNode` or from a `text <--` inserter, and whether it
  * is the first placement or a later re-placement (move, steal, reconcile). The text still
  * renders into the default slot, and stays live.
  */
class TextInserterSlotMoveSpec extends UnitSpec {

  /** Asserts one raw-text-in-named-slot report per expected slot name, in order. */
  private def assertSlotErrors(errors: mutable.Buffer[Throwable], expectedSlotNames: String*): Unit = {
    val messages = errors.toList.map(_.getMessage)
    withClue(s"Errors reported:\n${messages.mkString("\n---\n")}\n") {
      messages.size shouldBe expectedSlotNames.size
      messages.zip(expectedSlotNames).foreach { case (message, slotName) =>
        assert(message.contains(s"raw text node"))
        assert(message.contains(s"into the `$slotName` slot"))
      }
    }
  }

  it("REFERENCE: a plain TextNode item stolen between two slotted lists is reported on every placement") {
    val textNode = new TextNode("hi")
    val items1 = Var[List[Inserter]](Nil)
    val items2 = Var[List[Inserter]](Nil)

    mount(
      div(
        div("L1", new Slot("prefix")(children <-- items1.signal)),
        div("L2", new Slot("prefix")(children <-- items2.signal))
      )
    )

    withClue("placement in the slotted L1 is reported:") {
      withCollectedAirstreamErrors { errors =>
        items1.set(List(textNode))
        assertSlotErrors(errors, "prefix")
      }
      expectNode(
        div.of(
          div.of("L1", sentinel, "hi", sentinel),
          div.of("L2", sentinel, sentinel)
        )
      )
    }

    withClue("add-first steal into the slotted L2 is reported too:") {
      withCollectedAirstreamErrors { errors =>
        items2.set(List(textNode))
        items1.set(Nil)
        assertSlotErrors(errors, "prefix")
      }
      expectNode(
        div.of(
          div.of("L1", sentinel, sentinel),
          div.of("L2", sentinel, "hi", sentinel)
        )
      )
    }
  }

  it("a `text <--` item stolen between two identically-slotted lists is reported on every placement, and stays live") {
    val tracker = createEventTracker()
    val textVar = Var("hi")
    val items1 = Var[List[Inserter]](Nil)
    val items2 = Var[List[Inserter]](Nil)
    val dynText: Inserter = tracker.text("t", textVar.signal)

    mount(
      div(
        div("L1", new Slot("prefix")(children <-- items1.signal)),
        div("L2", new Slot("prefix")(children <-- items2.signal))
      )
    )

    withClue("placement in the slotted L1 is reported, as in the REFERENCE:") {
      withCollectedAirstreamErrors { errors =>
        items1.set(List(dynText))
        assertSlotErrors(errors, "prefix")
      }
      tracker.assertEvents(_.textUpdated("t", "hi")).clear()
      expectNode(
        div.of(
          div.of("L1", sentinel, sentinel, "hi", sentinel, sentinel),
          div.of("L2", sentinel, sentinel)
        )
      )
    }

    withClue("add-first steal into the slotted L2 is reported too, as in the REFERENCE:") {
      withCollectedAirstreamErrors { errors =>
        items2.set(List(dynText))
        items1.set(Nil)
        assertSlotErrors(errors, "prefix")
      }
      tracker.assertNoEvents.clear()
      expectNode(
        div.of(
          div.of("L1", sentinel, sentinel),
          div.of("L2", sentinel, sentinel, "hi", sentinel, sentinel)
        )
      )
    }

    withClue("still live in L2; updating the text in place is not a slotting attempt:") {
      withCollectedAirstreamErrors { errors =>
        textVar.set("bye")
        assertSlotErrors(errors)
      }
      tracker.assertEvents(_.textUpdated("t", "bye")).clear()
      expectNode(
        div.of(
          div.of("L1", sentinel, sentinel),
          div.of("L2", sentinel, sentinel, "bye", sentinel, sentinel)
        )
      )
    }
  }

  it("a `text <--` item re-stolen between two differently-slotted sibling lists under one parent is reported on every placement") {
    // Same-parent layout: the steal-back is a raw same-parent reposition followed by a slot
    // re-affirm, a different path than the cross-parent transfer above.
    val tracker = createEventTracker()
    val textVar = Var("hi")
    val items1 = Var[List[Inserter]](Nil)
    val items2 = Var[List[Inserter]](Nil)
    val dynText: Inserter = tracker.text("t", textVar.signal)

    mount(
      div(
        new Slot("a")(children <-- items1.signal),
        new Slot("b")(children <-- items2.signal)
      )
    )

    withClue("placement in the `a`-slotted list is reported:") {
      withCollectedAirstreamErrors { errors =>
        items1.set(List(dynText))
        assertSlotErrors(errors, "a")
      }
      tracker.assertEvents(_.textUpdated("t", "hi")).clear()
      expectNode(div.of(sentinel, sentinel, "hi", sentinel, sentinel, sentinel, sentinel))
    }

    withClue("steal into the `b`-slotted sibling list is reported:") {
      withCollectedAirstreamErrors { errors =>
        items2.set(List(dynText))
        assertSlotErrors(errors, "b")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, "hi", sentinel, sentinel))
    }

    withClue("steal back into the `a`-slotted list (stale re-emit) is reported:") {
      withCollectedAirstreamErrors { errors =>
        items1.set(List(dynText))
        assertSlotErrors(errors, "a")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, "hi", sentinel, sentinel, sentinel, sentinel))
    }

    withClue("still live after the round trip:") {
      withCollectedAirstreamErrors { errors =>
        textVar.set("bye")
        assertSlotErrors(errors)
      }
      tracker.assertEvents(_.textUpdated("t", "bye")).clear()
      expectNode(div.of(sentinel, sentinel, "bye", sentinel, sentinel, sentinel, sentinel))
    }
  }

  it("a `text <--` item re-emitted in place by its slotted list is reported again, like a plain TextNode item") {
    // Reports are intentionally not deduplicated (see SlotSpec's raw text node test).
    val tracker = createEventTracker()
    val items = Var[List[Inserter]](Nil)
    val dynText: Inserter = tracker.text("t", Val("hi"))

    mount(div(new Slot("prefix")(children <-- items.signal)))

    withClue("placement is reported:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(dynText))
        assertSlotErrors(errors, "prefix")
      }
      tracker.assertEvents(_.textUpdated("t", "hi")).clear()
      expectNode(div.of(sentinel, sentinel, "hi", sentinel, sentinel))
    }

    withClue("in-place re-emit is reported again, without re-rendering:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(dynText))
        assertSlotErrors(errors, "prefix")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel, "hi", sentinel, sentinel))
    }
  }

  it("a slotted `text <--` applied directly to an element is reported on placement and on re-placement") {
    val tracker = createEventTracker()
    val dynText = tracker.text("t", Val("hi"))
    val el = div()

    mount(el)

    withClue("placement is reported:") {
      withCollectedAirstreamErrors { errors =>
        el.amend(new Slot("prefix")(dynText))
        assertSlotErrors(errors, "prefix")
      }
      tracker.assertEvents(_.textUpdated("t", "hi")).clear()
      expectNode(div.of(sentinel, "hi"))
    }

    withClue("re-placement is reported again, without re-rendering:") {
      withCollectedAirstreamErrors { errors =>
        el.amend(new Slot("prefix")(dynText))
        assertSlotErrors(errors, "prefix")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, "hi"))
    }
  }

  it("onMountInsert reports a slotted text inserter once on first placement") {
    val tracker = createEventTracker()
    val host = div(onMountInsert(_ => new Slot("prefix")(tracker.text("t", Val("hi"))).head))

    withCollectedAirstreamErrors { errors =>
      mount(host)
      assertSlotErrors(errors, "prefix")
    }
    tracker.assertEvents(_.textUpdated("t", "hi")).clear()
    expectNode(div.of(sentinel, sentinel, "hi"))
  }

  it("onMountInsert reports only the new slotted text when replacing a group on remount") {
    val tracker = createEventTracker()
    var first = true
    val host = div(onMountInsert { _ =>
      if (first) tracker.text("old", Val("old"))
      else new Slot("prefix")(tracker.text("new", Val("new"))).head
    })

    mount(host)
    tracker.assertEvents(_.textUpdated("old", "old")).clear()
    expectNode(div.of(sentinel, sentinel, "old"))

    // --

    unmount()
    first = false
    withCollectedAirstreamErrors { errors =>
      mount(host)
      assertSlotErrors(errors, "prefix")
      assert(errors.head.getMessage.contains("raw text node `new`"))
    }
    tracker.assertEvents(_.textUpdated("new", "new")).clear()
    expectNode(div.of(sentinel, sentinel, "new"))
  }

  it("a slotted `text.maybe <--` is reported each time it inserts its text node") {
    val textOptVar = Var(Option("hi"))
    val el = div()

    mount(el)

    withClue("placement with Some is reported:") {
      withCollectedAirstreamErrors { errors =>
        el.amend(new Slot("prefix")(text.maybe <-- textOptVar.signal))
        assertSlotErrors(errors, "prefix")
      }
      expectNode(div.of(sentinel, "hi"))
    }

    withClue("Some -> None removes the text, nothing to report:") {
      withCollectedAirstreamErrors { errors =>
        textOptVar.set(None)
        assertSlotErrors(errors)
      }
      expectNode(div.of(sentinel))
    }

    withClue("None -> Some inserts a new text node, reported again:") {
      withCollectedAirstreamErrors { errors =>
        textOptVar.set(Some("bye"))
        assertSlotErrors(errors, "prefix")
      }
      expectNode(div.of(sentinel, "bye"))
    }

    withClue("Some -> Some updates the text in place, nothing to report:") {
      withCollectedAirstreamErrors { errors =>
        textOptVar.set(Some("ciao"))
        assertSlotErrors(errors)
      }
      expectNode(div.of(sentinel, "ciao"))
    }
  }

  // -- Moves combined with text updates --

  /** Moves `text <--` from the `a`-slotted list to the `b`-slotted list (add-first steal),
    * updating its text in the same transaction, in the given order.
    */
  private def testMoveWithTextUpdate(textFirst: Boolean): Unit = {
    val tracker = createEventTracker()
    val textVar = Var("hi")
    val slotVar = Var("a")
    val dynText: Inserter = tracker.text("t", textVar.signal)
    // `b` list goes first, so that it steals the item before the `a` list drops it.
    val root = div(
      new Slot("b")(children <-- slotVar.signal.map(s => if (s == "b") List(dynText) else Nil)),
      new Slot("a")(children <-- slotVar.signal.map(s => if (s == "a") List(dynText) else Nil))
    )

    withClue("placement in the `a`-slotted list on mount is reported:") {
      withCollectedAirstreamErrors { errors =>
        mount(root)
        assertSlotErrors(errors, "a")
      }
      tracker.assertEvents(_.textUpdated("t", "hi")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, "hi", sentinel, sentinel))
    }

    withClue("move to `b` with a text update in the same transaction is reported:") {
      val textRef = root.ref.childNodes(4)
      withCollectedAirstreamErrors { errors =>
        if (textFirst) {
          Var.set(textVar -> "bye", slotVar -> "b")
        } else {
          Var.set(slotVar -> "b", textVar -> "bye")
        }
        assertSlotErrors(errors, "b")
      }
      tracker.assertEvents(_.textUpdated("t", "bye")).clear()
      expectNode(div.of(sentinel, sentinel, "bye", sentinel, sentinel, sentinel, sentinel))
      assert(root.ref.childNodes(2) eq textRef, "the same text node should have moved, not been re-created")
    }

    withClue("move back to `a` with a text update in the same transaction is reported:") {
      withCollectedAirstreamErrors { errors =>
        if (textFirst) {
          Var.set(textVar -> "ciao", slotVar -> "a")
        } else {
          Var.set(slotVar -> "a", textVar -> "ciao")
        }
        // #Note: `a` list comes second, so here the `b` list drops the item before the `a`
        //  list re-places it: a remove + fresh placement, not a move. Reported all the same.
        assertSlotErrors(errors, "a")
      }
      tracker.assertEvents(_.textUpdated("t", "ciao")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, "ciao", sentinel, sentinel))
    }
  }

  it("a `text <--` item moved to another slot in the same transaction as its text update (text first) is reported") {
    testMoveWithTextUpdate(textFirst = true)
  }

  it("a `text <--` item moved to another slot in the same transaction as its text update (move first) is reported") {
    testMoveWithTextUpdate(textFirst = false)
  }

  it("a slotted `text.maybe <--` moved to another slot while empty is reported when its text appears") {
    val textOptVar = Var(Option("hi"))
    val items1 = Var[List[Inserter]](Nil)
    val items2 = Var[List[Inserter]](Nil)
    val dynText: Inserter = text.maybe <-- textOptVar.signal

    mount(
      div(
        new Slot("a")(children <-- items1.signal),
        new Slot("b")(children <-- items2.signal)
      )
    )

    withClue("placement in the `a`-slotted list is reported:") {
      withCollectedAirstreamErrors { errors =>
        items1.set(List(dynText))
        assertSlotErrors(errors, "a")
      }
      expectNode(div.of(sentinel, sentinel, "hi", sentinel, sentinel, sentinel, sentinel))
    }

    withClue("Some -> None, nothing to report:") {
      withCollectedAirstreamErrors { errors =>
        textOptVar.set(None)
        assertSlotErrors(errors)
      }
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, sentinel, sentinel))
    }

    withClue("steal into the `b`-slotted list while empty, nothing to report:") {
      withCollectedAirstreamErrors { errors =>
        items2.set(List(dynText))
        assertSlotErrors(errors)
      }
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, sentinel, sentinel))
    }

    withClue("None -> Some inserts the text into the new slot, reported with the new slot:") {
      withCollectedAirstreamErrors { errors =>
        textOptVar.set(Some("bye"))
        assertSlotErrors(errors, "b")
      }
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel, "bye", sentinel, sentinel))
    }
  }

  it("a slotted `text <--` moved into an unmounted element and updated there is reported on the move, and again on mount") {
    val tracker = createEventTracker()
    val textVar = Var("hi")
    val dynText = tracker.text("t", textVar.signal)
    val el1 = div()
    val el2 = div()

    mount(div(el1))

    withClue("placement into slot `a` of the mounted el1 is reported:") {
      withCollectedAirstreamErrors { errors =>
        el1.amend(new Slot("a")(dynText))
        assertSlotErrors(errors, "a")
      }
      tracker.assertEvents(_.textUpdated("t", "hi")).clear()
      expectNode(div.of(div.of(sentinel, "hi")))
    }

    withClue("move into slot `b` of the unmounted el2 is reported:") {
      withCollectedAirstreamErrors { errors =>
        el2.amend(new Slot("b")(dynText))
        assertSlotErrors(errors, "b")
      }
      tracker.assertNoEvents.clear()
      expectNode(div.of(div.of()))
    }

    withClue("text update while unmounted is not observed, nothing to report:") {
      withCollectedAirstreamErrors { errors =>
        textVar.set("bye")
        assertSlotErrors(errors)
      }
      tracker.assertNoEvents.clear()
    }

    withClue("mounting el2 renders the latest text into slot `b`, reported again:") {
      withCollectedAirstreamErrors { errors =>
        unmount()
        mount(el2)
        assertSlotErrors(errors, "b")
      }
      tracker.assertEvents(_.textUpdated("t", "bye")).clear()
      expectNode(div.of(sentinel, "bye"))
    }
  }
}
