package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.{CollectionCommand, Inserter}
import com.raquo.laminar.nodes.Slot
import com.raquo.laminar.utils.UnitSpec
import org.scalajs.dom

import scala.scalajs.js

/** Intruders (untracked nodes inside a trailing-sentinel span) follow the plain-element
  * analogy: they move with their span (following its slot), are removed when their span's
  * content is removed, and are left in place (but reported) while the list lives on. If the
  * trailing sentinel is misplaced, Laminar stops treating the nodes past its content as
  * intruders. See notes/intruders.md.
  *
  * Also pins how intruders interact with kept items (items reused out of torn-down
  * content, see notes/kept-items.md): a kept item must never be mistaken for an intruder.
  */
class InserterIntruderSpec extends UnitSpec {

  /** A raw element created outside Laminar, to stand in for third-party DOM content. */
  private def foreignEl(text: String): dom.Element = {
    val el = dom.document.createElement("div")
    el.textContent = text
    el
  }

  private def commentNodes(el: HtmlElement): List[dom.Node] = {
    val childNodes = el.ref.childNodes
    (0 until childNodes.length).map(childNodes(_)).filter(_.nodeType == dom.Node.COMMENT_NODE).toList
  }

  private def slotOf(el: dom.Element): js.UndefOr[String] = {
    if (el.hasAttribute("slot")) {
      el.getAttribute("slot")
    } else {
      js.undefined
    }
  }

  // -- Moves --

  it("REFERENCE: a plain element moving between two lists carries its foreign child along") {
    val foreign = foreignEl("X")
    val g = div("g")
    val items1 = Var(List[HtmlElement](g))
    val items2 = Var(List.empty[HtmlElement])
    val p1 = div(children <-- items1.signal)
    val p2 = div(children <-- items2.signal)
    mount(div(
      p1,
      p2
    ))
    external.appendChild(g, foreign)

    items2.set(List(g))
    items1.set(Nil)
    expectNode(div.of(
      div.of(sentinel, sentinel),
      div.of(sentinel, div.of("g", div.of("X")), sentinel)
    ))
  }

  it("a nested group moving to another parent carries its intruder along, in place, without reporting it") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(a, b))
    val items1 = Var(List[Inserter](g))
    val items2 = Var(List.empty[Inserter])
    val p1 = div(children <-- items1.signal)
    val p2 = div(children <-- items2.signal)
    mount(div(
      p1,
      p2
    ))
    tracker.assertEvents(
      _.mounted("a"),
      _.mounted("b")
    ).clear()

    withClue("external code inserts an intruder between a and b:") {
      external.insertBefore(x, referenceChild = b)
      expectNode(div.of(
        div.of(sentinel, sentinel, span.of("a"), div.of("X"), span.of("b"), sentinel, sentinel),
        div.of(sentinel, sentinel)
      ))
      tracker.assertNoEvents.clear()
    }

    withClue("moving the group into p2 carries the intruder along, in its place, without reporting it:") {
      items2.set(List(g))
      expectNode(div.of(
        div.of(sentinel, sentinel),
        div.of(sentinel, sentinel, span.of("a"), div.of("X"), span.of("b"), sentinel, sentinel)
      ))
      tracker.assertNoEvents.clear()
    }

    withClue("p1 dropping the moved group has nothing to tear down, and reports nothing:") {
      items1.set(Nil)
      expectNode(div.of(
        div.of(sentinel, sentinel),
        div.of(sentinel, sentinel, span.of("a"), div.of("X"), span.of("b"), sentinel, sentinel)
      ))
      tracker.assertNoEvents.clear()
    }

    withClue("removing the group from p2 reports the intruder, and removes it there:") {
      withCollectedIntruders { intruders =>
        items2.set(Nil)
        assert(intruders.toList == List(x))
      }
      assert(x.parentNode == null)
      expectNode(div.of(
        div.of(sentinel, sentinel),
        div.of(sentinel, sentinel)
      ))
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
    }
  }

  it("a nested group moving within the same parent carries its intruder along, without reporting it") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val c = tracker.createSpan("c")
    tracker.clear()
    val g: Inserter = children <-- Val(List(a))
    val h: Inserter = children <-- Val(List(c))
    val items = Var(List[Inserter](g, h))
    mount(div(children <-- items.signal))
    tracker.clear()

    withClue("external code inserts an intruder after a, inside g's span:") {
      external.insertAfter(foreignEl("X"), referenceChild = a)
      expectNode(div.of(sentinel, sentinel, span.of("a"), div.of("X"), sentinel, sentinel, span.of("c"), sentinel, sentinel))
      tracker.assertNoEvents.clear()
    }

    withClue("swapping g and h carries the intruder along with g:") {
      items.set(List(h, g))
      expectNode(div.of(sentinel, sentinel, span.of("c"), sentinel, sentinel, span.of("a"), div.of("X"), sentinel, sentinel))
      tracker.assertNoEvents.clear()
    }
  }

  // -- Slots --

  it("an intruder follows its group into a slot on another parent, and out of it") {
    val a = span("a")
    val b = span("b")
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(a, b))
    val plainItems = Var(List[Inserter](g))
    val prefixItems = Var(List.empty[Inserter])
    mount(div(
      div(children <-- plainItems.signal),
      div(new Slot("prefix")(children <-- prefixItems.signal))
    ))
    external.insertBefore(x, referenceChild = b)

    withClue("moving into the prefix slot slots the intruder too:") {
      prefixItems.set(List(g))
      plainItems.set(Nil)
      assert(a.ref.getAttribute("slot") == "prefix")
      assert(slotOf(x) == js.defined("prefix"))
    }

    withClue("moving out of the slot clears the intruder's slot too:") {
      plainItems.set(List(g))
      prefixItems.set(Nil)
      assert(!a.ref.hasAttribute("slot"))
      assert(!x.hasAttribute("slot"))
    }
  }

  it("an intruder follows its group between two slots of the same parent") {
    val a = span("a")
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(a))
    val aItems = Var(List[Inserter](g))
    val bItems = Var(List.empty[Inserter])
    mount(div(
      new Slot("a")(children <-- aItems.signal),
      new Slot("b")(children <-- bItems.signal)
    ))
    external.insertAfter(x, referenceChild = a)
    x.setAttribute("slot", "a") // in the group's slot, like it would be after following it

    bItems.set(List(g))
    aItems.set(Nil)
    assert(a.ref.getAttribute("slot") == "b")
    assert(slotOf(x) == js.defined("b"))
  }

  it("an intruder whose slot differs from its group's slot keeps it, through moves in and out of slots") {
    val a = span("a")
    val withOwnSlot = foreignEl("own")
    val withNoSlot = foreignEl("none")
    val text = dom.document.createTextNode("text")
    val g: Inserter = children <-- Val(List(a))
    val aItems = Var(List[Inserter](g))
    val bItems = Var(List.empty[Inserter])
    val plainItems = Var(List.empty[Inserter])
    mount(div(
      new Slot("a")(children <-- aItems.signal),
      new Slot("b")(children <-- bItems.signal),
      div(children <-- plainItems.signal)
    ))
    external.insertAfter(withOwnSlot, referenceChild = a)
    external.insertAfter(withNoSlot, referenceChild = a)
    external.insertAfter(text, referenceChild = a)
    withOwnSlot.setAttribute("slot", "mine")

    withClue("between two slots of the same parent:") {
      bItems.set(List(g))
      aItems.set(Nil)
      assert(a.ref.getAttribute("slot") == "b")
      assert(slotOf(withOwnSlot) == js.defined("mine"))
      assert(slotOf(withNoSlot) == js.undefined) // not in the group's slot "a" before, so it's not following it
      assert(text.parentNode eq a.ref.parentNode) // moved along, can't be slotted
    }

    withClue("out of the slot, to another parent:") {
      plainItems.set(List(g))
      bItems.set(Nil)
      assert(!a.ref.hasAttribute("slot"))
      assert(slotOf(withOwnSlot) == js.defined("mine"))
      assert(slotOf(withNoSlot) == js.undefined)
      assert(text.parentNode eq a.ref.parentNode)
    }
  }

  // -- Removal --

  it("removing a nested group removes its intruder once, and the outer list doesn't report it again") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    val d = tracker.createSpan("d")
    tracker.clear()
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(a, b))
    val items = Var(List[Inserter](g, c))
    mount(div(children <-- items.signal))
    tracker.clear()

    withClue("external code inserts an intruder between a and b:") {
      external.insertBefore(x, referenceChild = b)
      tracker.assertNoEvents.clear()
    }

    withClue("dropping g unmounts its content, and reports and removes the intruder:") {
      withCollectedIntruders { intruders =>
        items.set(List(c))
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(sentinel, span.of("c"), sentinel))
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
    }

    withClue("the intruder is gone, so the outer list's next update reports nothing:") {
      items.set(List(c, d))
      expectNode(div.of(sentinel, span.of("c"), span.of("d"), sentinel))
      tracker.assertEvents(_.mounted("d")).clear()
    }
  }

  // -- Misplaced trailing sentinel --

  it("a list whose trailing sentinel was removed stops at the end of its content, without reporting the nodes after it") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val items = Var(List[HtmlElement](a, b))
    val host = div(
      children <-- items.signal,
      span("static")
    )
    mount(host)
    tracker.clear()

    withClue("external code removes the list's trailing sentinel:") {
      val trailingSentinel = commentNodes(host)(1)
      host.ref.removeChild(trailingSentinel)
      expectNode(div.of(sentinel, span.of("a"), span.of("b"), span.of("static")))
    }

    withClue("dropping b removes it, reports the misplaced sentinel, and leaves the static sibling alone:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(a))
        assert(errors.size == 1, errors.map(_.getMessage))
        assert(errors.head.getMessage.startsWith("MisplacedSentinel: "), errors.head.getMessage)
      }
      expectNode(div.of(sentinel, span.of("a"), span.of("static")))
      tracker.assertEvents(_.unmounted("b")).clear()
    }
  }

  it("tearing down a group whose trailing sentinel was removed doesn't remove the nodes after its content") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    tracker.clear()
    val g: Inserter = children <-- Val(List(a, b))
    val items = Var(List[Inserter](g, c))
    val host = div(
      children <-- items.signal,
      span("static")
    )
    mount(host)
    tracker.clear()

    withClue("external code removes g's trailing sentinel:") {
      val gTrailingSentinel = commentNodes(host)(2)
      host.ref.removeChild(gTrailingSentinel)
      expectNode(div.of(sentinel, sentinel, span.of("a"), span.of("b"), span.of("c"), sentinel, span.of("static")))
    }

    withClue("dropping g removes its own content, reports the misplaced sentinel, and leaves c and the rest alone:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(c))
        assert(errors.size == 1, errors.map(_.getMessage))
        assert(errors.head.getMessage.startsWith("MisplacedSentinel: "), errors.head.getMessage)
      }
      expectNode(div.of(sentinel, span.of("c"), sentinel, span.of("static")))
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
    }
  }

  it("a group whose trailing sentinel was removed moves to another parent without taking the nodes after its content") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val g: Inserter = children <-- Val(List(a, b))
    val items1 = Var(List[Inserter](g))
    val items2 = Var(List.empty[Inserter])
    val p1 = div(
      children <-- items1.signal,
      span("static")
    )
    val p2 = div(children <-- items2.signal)
    mount(div(
      p1,
      p2
    ))
    tracker.clear()

    withClue("external code removes g's trailing sentinel:") {
      val gTrailingSentinel = commentNodes(p1)(2)
      p1.ref.removeChild(gTrailingSentinel)
    }

    withClue("moving g into p2 moves only its content, reports the misplaced sentinel, and restores it in p2:") {
      withCollectedAirstreamErrors { errors =>
        items2.set(List(g))
        assert(errors.size == 1, errors.map(_.getMessage))
        assert(errors.head.getMessage.startsWith("MisplacedSentinel: "), errors.head.getMessage)
      }
      items1.set(Nil)
      expectNode(div.of(
        div.of(sentinel, sentinel, span.of("static")),
        div.of(sentinel, sentinel, span.of("a"), span.of("b"), sentinel, sentinel)
      ))
      tracker.assertNoEvents.clear()
    }
  }

  it("tearing down a group whose trailing sentinel was removed still removes its content after an intruder") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    tracker.clear()
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(a, b))
    val items = Var(List[Inserter](g, c))
    val host = div(
      children <-- items.signal,
      span("static")
    )
    mount(host)
    tracker.clear()

    withClue("external code inserts a node between a and b, and removes g's trailing sentinel:") {
      external.insertBefore(x, referenceChild = b)
      val gTrailingSentinel = commentNodes(host)(2)
      host.ref.removeChild(gTrailingSentinel)
      expectNode(div.of(sentinel, sentinel, span.of("a"), div.of("X"), span.of("b"), span.of("c"), sentinel, span.of("static")))
    }

    withClue("dropping g removes both a and b, and leaves the foreign node, c and the rest alone:") {
      withCollectedIntruders { intruders =>
        withCollectedAirstreamErrors { errors =>
          items.set(List(c))
          assert(errors.size == 1, errors.map(_.getMessage))
          assert(errors.head.getMessage.startsWith("MisplacedSentinel: "), errors.head.getMessage)
        }
        // The foreign node is in the outer list's span now, so the outer list reports it.
        assert(intruders.toList == List(x))
      }
      // #Note: the outer list places c right after its sentinel, before the foreign node.
      expectNode(div.of(sentinel, span.of("c"), div.of("X"), sentinel, span.of("static")))
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
    }
  }

  it("a group whose trailing sentinel was removed moves all of its content to another parent, past an intruder") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(a, b))
    val items1 = Var(List[Inserter](g))
    val items2 = Var(List.empty[Inserter])
    val p1 = div(
      children <-- items1.signal,
      span("static")
    )
    val p2 = div(children <-- items2.signal)
    mount(div(
      p1,
      p2
    ))
    tracker.clear()

    withClue("external code inserts a node between a and b, and removes g's trailing sentinel:") {
      external.insertBefore(x, referenceChild = b)
      val gTrailingSentinel = commentNodes(p1)(2)
      p1.ref.removeChild(gTrailingSentinel)
    }

    withClue("moving g into p2 moves a and b, and leaves the foreign node in p1:") {
      withCollectedAirstreamErrors { errors =>
        items2.set(List(g))
        assert(errors.size == 1, errors.map(_.getMessage))
        assert(errors.head.getMessage.startsWith("MisplacedSentinel: "), errors.head.getMessage)
      }
      withCollectedIntruders { intruders =>
        items1.set(Nil)
        // The foreign node is in p1's list's span now, so that list reports it.
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(
        div.of(sentinel, div.of("X"), sentinel, span.of("static")),
        div.of(sentinel, sentinel, span.of("a"), span.of("b"), sentinel, sentinel)
      ))
      tracker.assertNoEvents.clear()
    }
  }

  // -- Kept items --

  it("a kept item whose turn comes AFTER its group's teardown is not mistaken for an intruder") {
    // `k` is nested in `g`. The new list drops `g` before reaching `k`, so `g`'s teardown
    // keeps `k` in place, untracked, until the diff places it on its turn.
    val tracker = createEventTracker()
    val k = tracker.createSpan("k")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    tracker.clear()
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(k, b))
    val items = Var(List[Inserter](g, c))
    mount(div(children <-- items.signal))
    tracker.clear()

    withClue("external code inserts an intruder between k and b:") {
      external.insertBefore(x, referenceChild = b)
      expectNode(div.of(sentinel, sentinel, span.of("k"), div.of("X"), span.of("b"), sentinel, span.of("c"), sentinel))
      tracker.assertNoEvents.clear()
    }

    withClue("dropping g keeps k (no re-mount), and reports and removes only the intruder:") {
      withCollectedIntruders { intruders =>
        items.set(List(c, k))
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(sentinel, span.of("c"), span.of("k"), sentinel))
      tracker.assertEvents(_.unmounted("b")).clear()
    }

    withClue("k is tracked by the outer list now – reordering it is clean:") {
      items.set(List(k, c))
      expectNode(div.of(sentinel, span.of("k"), span.of("c"), sentinel))
      tracker.assertNoEvents.clear()
    }

    withClue("removing k from the outer list unmounts it once:") {
      items.set(List(c))
      expectNode(div.of(sentinel, span.of("c"), sentinel))
      tracker.assertEvents(_.unmounted("k")).clear()
    }
  }

  it("a kept item whose turn comes BEFORE its group's teardown is not mistaken for an intruder") {
    // `k` is nested in `g`. The new list reaches `k` before dropping `g`, so the diff takes
    // `k` out of `g` first, and `g`'s teardown no longer contains it.
    val tracker = createEventTracker()
    val k = tracker.createSpan("k")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    tracker.clear()
    val x = foreignEl("X")
    val g: Inserter = children <-- Val(List(b, k))
    val items = Var(List[Inserter](c, g))
    mount(div(children <-- items.signal))
    tracker.clear()

    withClue("external code inserts an intruder between b and k:") {
      external.insertBefore(x, referenceChild = k)
      expectNode(div.of(sentinel, span.of("c"), sentinel, span.of("b"), div.of("X"), span.of("k"), sentinel, sentinel))
      tracker.assertNoEvents.clear()
    }

    withClue("dropping g keeps k (no re-mount), and reports and removes only the intruder:") {
      withCollectedIntruders { intruders =>
        items.set(List(k, c))
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(sentinel, span.of("k"), span.of("c"), sentinel))
      tracker.assertEvents(_.unmounted("b")).clear()
    }

    withClue("k is tracked by the outer list now – a further update is clean:") {
      items.set(List(c, k))
      expectNode(div.of(sentinel, span.of("c"), span.of("k"), sentinel))
      tracker.assertNoEvents.clear()
    }
  }

  it("a kept item from a doubly-nested group survives, while the intruders at both levels are removed") {
    val tracker = createEventTracker()
    val k = tracker.createSpan("k")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    val e = tracker.createSpan("e")
    tracker.clear()
    val x1 = foreignEl("X1")
    val x2 = foreignEl("X2")
    val inner: Inserter = children <-- Val(List(k, b))
    val outerGroup: Inserter = children <-- Val(List[Inserter](inner, e))
    val items = Var(List[Inserter](outerGroup, c))
    mount(div(children <-- items.signal))
    tracker.clear()

    withClue("external code inserts an intruder into each group's span:") {
      external.insertBefore(x1, referenceChild = e) // in outerGroup, after inner
      external.insertBefore(x2, referenceChild = b) // in inner, between k and b
      expectNode(div.of(
        sentinel,
        sentinel, // outerGroup
        sentinel, // inner
        span.of("k"),
        div.of("X2"),
        span.of("b"),
        sentinel, // inner
        div.of("X1"),
        span.of("e"),
        sentinel, // outerGroup
        span.of("c"),
        sentinel
      ))
      tracker.assertNoEvents.clear()
    }

    withClue("dropping outerGroup keeps k (no re-mount), and reports and removes both intruders:") {
      withCollectedIntruders { intruders =>
        items.set(List(c, k))
        // #Note: inner is torn down first, as part of outerGroup's teardown walk
        assert(intruders.toList == List(x2, x1))
      }
      expectNode(div.of(sentinel, span.of("c"), span.of("k"), sentinel))
      tracker.assertEvents(
        _.unmounted("b"),
        _.unmounted("e")
      ).clear()
    }

    withClue("k is tracked by the outer list now – a further update is clean:") {
      items.set(List(k))
      expectNode(div.of(sentinel, span.of("k"), sentinel))
      tracker.assertEvents(_.unmounted("c")).clear()
    }
  }

  it("an unmount hook that updates the list during a teardown with kept items doesn't see them as intruders") {
    // While `g` is torn down, `k` is kept but untracked. `b`'s unmount hook runs during that
    // time, and its update must only run after `k` is placed and tracked.
    val tracker = createEventTracker()
    val k = tracker.createSpan("k")
    val c = tracker.createSpan("c")
    val d = tracker.createSpan("d")
    tracker.clear()
    lazy val items: Var[List[Inserter]] = Var(List[Inserter](g, c))
    lazy val b: Span = tracker.createSpan(
      "b",
      onUnmountCallback(_ => items.set(List(d, c, k)))
    )
    lazy val g: Inserter = children <-- Val(List(k, b))
    mount(div(children <-- items.signal))
    tracker.clear()

    withClue("dropping g keeps k, and b's unmount hook update lands afterwards, cleanly:") {
      items.set(List(c, k))
      expectNode(div.of(sentinel, span.of("d"), span.of("c"), span.of("k"), sentinel))
      tracker.assertEvents(
        _.unmounted("b"),
        _.mounted("d")
      ).clear()
    }
  }

  it("`children.command <--` ReplaceAll(minimizeDiff) keeps reused nodes, and removes the intruder") {
    val tracker = createEventTracker()
    val cmdBus = new EventBus[CollectionCommand[Node]]
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    tracker.clear()
    val x = foreignEl("X")
    mount(div(children.command <-- cmdBus.events))
    cmdBus.emit(CollectionCommand.Append(a))
    cmdBus.emit(CollectionCommand.Append(b))
    tracker.clear()

    withClue("external code inserts an intruder between a and b:") {
      external.insertBefore(x, referenceChild = b)
      expectNode(div.of(sentinel, span.of("a"), div.of("X"), span.of("b"), sentinel))
      tracker.assertNoEvents.clear()
    }

    withClue("ReplaceAll keeps b (no re-mount), unmounts a, and reports and removes the intruder:") {
      withCollectedIntruders { intruders =>
        cmdBus.emit(CollectionCommand.ReplaceAll(List(c, b), minimizeDiff = true))
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(sentinel, span.of("c"), span.of("b"), sentinel))
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("c")
      ).clear()
    }

    withClue("the kept b is tracked again – a later command is clean:") {
      cmdBus.emit(CollectionCommand.Remove(b))
      expectNode(div.of(sentinel, span.of("c"), sentinel))
      tracker.assertEvents(_.unmounted("b")).clear()
    }
  }

  it("`child <--` taking over a `children <--` span keeps its new child from the old content, and removes the intruder") {
    val tracker = createEventTracker()
    val childrenBus = new EventBus[List[Node]]
    val childBus = new EventBus[HtmlElement]
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val x = foreignEl("X")

    var dynamicInserter: Inserter = children <-- childrenBus.events
    val childInserter: Inserter = child <-- childBus.events
    val el = div(onMountInsert(_ => dynamicInserter))
    mount(el)
    childrenBus.emit(List(a, b))
    external.insertBefore(x, referenceChild = b)
    expectNode(div.of(sentinel, sentinel, span.of("a"), div.of("X"), span.of("b"), sentinel))
    unmount()
    dynamicInserter = childInserter
    mount(el)
    tracker.clear()

    withClue("`child <--` takes over with `a`: keeps it (no re-mount), unmounts b, removes the intruder:") {
      withCollectedIntruders { intruders =>
        childBus.emit(a)
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(sentinel, sentinel, span.of("a")))
      tracker.assertEvents(_.unmounted("b")).clear()
    }

    withClue("`a` is tracked by `child <--` now – replacing it is clean:") {
      childBus.emit(b)
      expectNode(div.of(sentinel, sentinel, span.of("b")))
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
    }
  }


  it("`children.command <--` ReplaceAll without minimizeDiff removes the intruder") {
    val tracker = createEventTracker()
    val cmdBus = new EventBus[CollectionCommand[Node]]
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    val c = tracker.createSpan("c")
    tracker.clear()
    val x = foreignEl("X")
    mount(div(children.command <-- cmdBus.events))
    cmdBus.emit(CollectionCommand.Append(a))
    cmdBus.emit(CollectionCommand.Append(b))
    tracker.clear()

    withClue("external code inserts an intruder between a and b:") {
      external.insertBefore(x, referenceChild = b)
      expectNode(div.of(sentinel, span.of("a"), div.of("X"), span.of("b"), sentinel))
    }

    withClue("ReplaceAll replaces a and b with c, and reports and removes the intruder:") {
      withCollectedIntruders { intruders =>
        cmdBus.emit(CollectionCommand.ReplaceAll(List(c), minimizeDiff = false))
        assert(intruders.toList == List(x))
      }
      assert(x.parentNode == null)
      expectNode(div.of(sentinel, span.of("c"), sentinel))
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("b"),
        _.mounted("c")
      ).clear()
    }
  }

  // -- Single-child list items --

  it("a `child <--` list item leaves the intruders in its span when it replaces its child, like a plain element") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val x = foreignEl("X")
    val childBus = new EventBus[HtmlElement]
    val g: Inserter = child <-- childBus.events
    mount(div(children <-- Val(List(g))))
    childBus.emit(a)
    tracker.assertEvents(_.mounted("a")).clear()

    withClue("external code inserts an intruder after a, inside the item's span:") {
      external.insertAfter(x, referenceChild = a)
      expectNode(div.of(sentinel, sentinel, span.of("a"), div.of("X"), sentinel, sentinel))
    }

    withClue("replacing a with b leaves the intruder in place, without reporting it:") {
      withCollectedIntruders { intruders =>
        childBus.emit(b)
        assert(intruders.isEmpty, intruders)
      }
      expectNode(div.of(sentinel, sentinel, span.of("b"), div.of("X"), sentinel, sentinel))
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
    }

    withClue("re-emitting b changes nothing:") {
      withCollectedIntruders { intruders =>
        childBus.emit(b)
        assert(intruders.isEmpty, intruders)
      }
      expectNode(div.of(sentinel, sentinel, span.of("b"), div.of("X"), sentinel, sentinel))
      tracker.assertNoEvents.clear()
    }
  }

  it("REFERENCE: a plain element's `child <--` leaves its foreign child when it replaces its own child") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val x = foreignEl("X")
    val childBus = new EventBus[HtmlElement]
    val item = div(child <-- childBus.events)
    mount(div(children <-- Val(List(item))))
    childBus.emit(a)
    tracker.assertEvents(_.mounted("a")).clear()

    withClue("external code inserts a foreign node after a, inside the item:") {
      external.insertAfter(x, referenceChild = a)
      expectNode(div.of(sentinel, div.of(sentinel, span.of("a"), div.of("X")), sentinel))
    }

    withClue("replacing a with b leaves the foreign node in place:") {
      childBus.emit(b)
      expectNode(div.of(sentinel, div.of(sentinel, span.of("b"), div.of("X")), sentinel))
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
    }
  }

  it("a `child.maybe <--` list item leaves the intruders in its span on None, since it replaces its child with an empty node") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    tracker.clear()
    val x = foreignEl("X")
    val maybeChildBus = new EventBus[Option[HtmlElement]]
    val g: Inserter = child.maybe <-- maybeChildBus.events
    mount(div(children <-- Val(List(g))))
    maybeChildBus.emit(Some(a))
    tracker.assertEvents(_.mounted("a")).clear()

    withClue("external code inserts an intruder after a, inside the item's span:") {
      external.insertAfter(x, referenceChild = a)
      expectNode(div.of(sentinel, sentinel, span.of("a"), div.of("X"), sentinel, sentinel))
    }

    withClue("None replaces a with an empty node, and leaves the intruder in place, without reporting it:") {
      withCollectedIntruders { intruders =>
        maybeChildBus.emit(None)
        assert(intruders.isEmpty, intruders)
      }
      expectNode(div.of(sentinel, sentinel, sentinel, div.of("X"), sentinel, sentinel))
      tracker.assertEvents(_.unmounted("a")).clear()
    }
  }

  it("a `text <--` list item leaves the intruders in its span when its text changes") {
    val x = foreignEl("X")
    val textBus = new EventBus[String]
    val g: Inserter = text <-- textBus.events
    val host = div(children <-- Val(List(g)))
    mount(host)
    textBus.emit("1")

    withClue("external code inserts an intruder after the text node, inside the item's span:") {
      val trailingSentinel = commentNodes(host)(2)
      host.ref.insertBefore(x, trailingSentinel)
      expectNode(div.of(sentinel, sentinel, "1", div.of("X"), sentinel, sentinel))
    }

    withClue("a new text leaves the intruder in place, without reporting it:") {
      withCollectedIntruders { intruders =>
        textBus.emit("2")
        assert(intruders.isEmpty, intruders)
      }
      expectNode(div.of(sentinel, sentinel, "2", div.of("X"), sentinel, sentinel))
    }
  }

  it("a `text.maybe <--` list item removes the intruders in its span on None, along with its text") {
    val x = foreignEl("X")
    val maybeTextBus = new EventBus[Option[String]]
    val g: Inserter = text.maybe <-- maybeTextBus.events
    val host = div(children <-- Val(List(g)))
    mount(host)
    maybeTextBus.emit(Some("1"))

    withClue("external code inserts an intruder after the text node, inside the item's span:") {
      val trailingSentinel = commentNodes(host)(2)
      host.ref.insertBefore(x, trailingSentinel)
      expectNode(div.of(sentinel, sentinel, "1", div.of("X"), sentinel, sentinel))
    }

    withClue("a new text leaves the intruder in place, without reporting it:") {
      withCollectedIntruders { intruders =>
        maybeTextBus.emit(Some("2"))
        assert(intruders.isEmpty, intruders)
      }
      expectNode(div.of(sentinel, sentinel, "2", div.of("X"), sentinel, sentinel))
    }

    withClue("None removes the text, and reports and removes the intruder:") {
      withCollectedIntruders { intruders =>
        maybeTextBus.emit(None)
        assert(intruders.toList == List(x))
      }
      assert(x.parentNode == null)
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel))
    }
  }

  // -- Remounting --

  it("an intruder stays in its span when the list's parent is unmounted and remounted") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val x = foreignEl("X")
    val items = Var(List(a))
    val host = div(children <-- items.signal)
    mount(host)
    tracker.clear()

    withClue("external code inserts an intruder after a:") {
      external.insertAfter(x, referenceChild = a)
    }

    withClue("remounting the parent re-renders the list, which reports the intruder, and leaves it in place:") {
      unmount()
      withCollectedIntruders { intruders =>
        mount(host)
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(sentinel, span.of("a"), div.of("X"), sentinel))
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("the next update reports the intruder, and leaves it in place:") {
      withCollectedIntruders { intruders =>
        items.set(List(a, b))
        assert(intruders.toList == List(x))
      }
      // #Note: b is placed right after a, the last placed item, before the intruder.
      expectNode(div.of(sentinel, span.of("a"), span.of("b"), div.of("X"), sentinel))
      tracker.assertEvents(_.mounted("b")).clear()
    }
  }

  it("an intruder stays in its span when `onMountInsert` parks and re-inserts its content") {
    val tracker = createEventTracker()
    val a = tracker.createSpan("a")
    val b = tracker.createSpan("b")
    tracker.clear()
    val x = foreignEl("X")
    val items = Var(List(a))
    val inserter: Inserter = children <-- items.signal
    val host = div(onMountInsert(_ => inserter))
    mount(host)
    tracker.clear()

    withClue("external code inserts an intruder after a:") {
      external.insertAfter(x, referenceChild = a)
      expectNode(div.of(sentinel, sentinel, span.of("a"), div.of("X"), sentinel))
    }

    withClue("remounting re-inserts the same inserter, which reports the intruder, and leaves it in place:") {
      unmount()
      withCollectedIntruders { intruders =>
        mount(host)
        assert(intruders.toList == List(x))
      }
      expectNode(div.of(sentinel, sentinel, span.of("a"), div.of("X"), sentinel))
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("a")
      ).clear()
    }

    withClue("the next update reports the intruder, and leaves it in place:") {
      withCollectedIntruders { intruders =>
        items.set(List(a, b))
        assert(intruders.toList == List(x))
      }
      // #Note: b is placed right after a, the last placed item, before the intruder.
      expectNode(div.of(sentinel, sentinel, span.of("a"), span.of("b"), div.of("X"), sentinel))
      tracker.assertEvents(_.mounted("b")).clear()
    }
  }

  // -- No intruders --

  /** Counts `compareDocumentPosition` calls, which Laminar only makes when it meets
    * an untracked node in a span with a trailing sentinel.
    */
  private def countPositionChecks(body: => Unit): Int = {
    val proto = js.Dynamic.global.Node.prototype
    val original = proto.compareDocumentPosition
    var count = 0
    val counting: js.ThisFunction1[js.Dynamic, js.Any, js.Any] = { (thiz, other) =>
      count += 1
      original.call(thiz, other)
    }
    proto.compareDocumentPosition = counting
    try {
      body
    } finally {
      proto.compareDocumentPosition = original
    }
    count
  }

  it("without intruders, inserters never check the position of their trailing sentinel") {
    val items = Var(List[Inserter]())
    val cmdBus = new EventBus[CollectionCommand[Node]]
    val childBus = new EventBus[HtmlElement]
    val maybeChildBus = new EventBus[Option[HtmlElement]]
    val textBus = new EventBus[String]
    val maybeTextBus = new EventBus[Option[String]]
    val a = span("a")
    val b = span("b")
    val c = span("c")
    val d = span("d")
    val g: Inserter = children <-- Val(List(span("g1"), span("g2")))
    val childItem: Inserter = child <-- childBus.events
    val maybeChildItem: Inserter = child.maybe <-- maybeChildBus.events
    val textItem: Inserter = text <-- textBus.events
    val maybeTextItem: Inserter = text.maybe <-- maybeTextBus.events
    val host = div(
      children <-- items.signal,
      children.command <-- cmdBus.events
    )

    withClue("`children <--` updates:") {
      val count = countPositionChecks {
        mount(host)
        items.set(List(a, b, g))
        items.set(List(g, b, a))
        items.set(List(b, g))
        items.set(List(b, g, childItem, maybeChildItem, textItem, maybeTextItem))
      }
      assert(count == 0)
    }

    withClue("emissions of single-child list items:") {
      val count = countPositionChecks {
        childBus.emit(c)
        childBus.emit(d)
        childBus.emit(d)
        maybeChildBus.emit(Some(span("m1")))
        maybeChildBus.emit(Some(span("m2")))
        maybeChildBus.emit(None)
        maybeChildBus.emit(Some(span("m3")))
        textBus.emit("t1")
        textBus.emit("t2")
        maybeTextBus.emit(Some("mt1"))
        maybeTextBus.emit(None)
        maybeTextBus.emit(Some("mt2"))
      }
      assert(count == 0)
    }

    withClue("`children.command <--` commands:") {
      val count = countPositionChecks {
        cmdBus.emit(CollectionCommand.Append(span("x1")))
        cmdBus.emit(CollectionCommand.Insert(span("x2"), atIndex = 0))
        cmdBus.emit(CollectionCommand.ReplaceAll(List(span("x3")), minimizeDiff = true))
        cmdBus.emit(CollectionCommand.ReplaceAll(List(span("x4")), minimizeDiff = false))
        cmdBus.emit(CollectionCommand.RemoveAll)
      }
      assert(count == 0)
    }

    withClue("remounting, and tearing down list items:") {
      val count = countPositionChecks {
        unmount()
        mount(host)
        items.set(List(a))
        items.set(Nil)
      }
      assert(count == 0)
    }

    withClue("an intruder does trigger the check, so the counts above are meaningful:") {
      val x = foreignEl("X")
      items.set(List(a))
      external.insertAfter(x, referenceChild = a)
      val count = countPositionChecks {
        withCollectedIntruders { intruders =>
          items.set(List(a, b))
          assert(intruders.toList == List(x))
        }
      }
      assert(count > 0)
    }
  }

}
