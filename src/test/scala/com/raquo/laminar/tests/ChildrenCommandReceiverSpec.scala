package com.raquo.laminar.tests

import com.raquo.domtestutils.matching.Rule
import com.raquo.laminar.api.L._
import com.raquo.laminar.domapi.{DomApi, DomError}
import com.raquo.laminar.fixtures.TestableOwner
import com.raquo.laminar.inserters.{CollectionCommand, DynamicInserter, InsertContext, Inserter}
import com.raquo.laminar.nodes.SentinelNode
import com.raquo.laminar.inserters.CollectionCommand.{Append, Insert, Prepend, Remove, RemoveAll, Replace, ReplaceAll}
import com.raquo.laminar.utils.UnitSpec
import org.scalajs.dom

import scala.collection.immutable
import scala.scalajs.js

class ChildrenCommandReceiverSpec extends UnitSpec {

  private val text0 = randomString("text0_")
  private val text00 = randomString("text00_")
  private val text1 = randomString("text1_")
  private val text2 = randomString("text2_")
  private val text3 = randomString("text3_")
  private val text4 = randomString("text4_")
  private val text5 = randomString("text5_")
//  private val text6 = randomString("text6_")
//  private val text7 = randomString("text7_")

  it("updates a list of children") {
    val commandBus = new EventBus[CollectionCommand[Node]]

    val span0 = span(text0)
    val span1 = span(text1)
    val div2 = div(text2)
    val div3 = div(text3)
    val span4 = span(text4)
    val span5 = span(text5)

    val el = div(
      "Hello",
      children.command <-- commandBus.events,
      div("World")
    )

    mount(el)
    expectChildren("none")

    commandBus.writer.onNext(Append(span0))
    expectChildren("append #1:", span of text0)

    commandBus.writer.onNext(Append(span1))
    expectChildren("append #2:", span of text0, span of text1)

    commandBus.writer.onNext(Prepend(div2))
    expectChildren("prepend:", div of text2, span of text0, span of text1)

    commandBus.writer.onNext(Remove(span0))
    expectChildren("remove:", div of text2, span of text1)

    commandBus.writer.onNext(Replace(span1, div3))
    expectChildren("replace:", div of text2, div of text3)

    commandBus.writer.onNext(Append(span4))
    expectChildren("append #3:", div of text2, div of text3, span of text4)

    commandBus.writer.onNext(Insert(span5, atIndex = 2))
    expectChildren("insert:", div of text2, div of text3, span of text5, span of text4)

    def expectChildren(clue: String, childRules: Rule*): Unit = {
      withClue(clue) {
        val first: Rule = "Hello"
        val last: Rule = div of "World"
        val rules: immutable.Seq[Rule] = first +: (sentinel: Rule) +: childRules :+ (sentinel: Rule) :+ last

        expectNode(div.of(rules: _*))
      }
    }
  }

  List(true, false).foreach { minimizeDiff =>

    it(s"RemoveAll and ReplaceAll (minimizeDiff = $minimizeDiff)") {
      val commandBus = new EventBus[CollectionCommand[Node]]

      val span0 = span(text0)
      val span1 = span(text1)
      val div2 = div(text2)
      val div3 = div(text3)
      val span4 = span(text4)

      val el = div(
        "Hello",
        children.command <-- commandBus.events,
        div("World")
      )

      mount(el)
      expectChildren("initial:")

      commandBus.writer.onNext(Append(span0))
      commandBus.writer.onNext(Append(span1))
      commandBus.writer.onNext(Prepend(div2))
      expectChildren(
        "built up:",
        div of text2,
        span of text0,
        span of text1
      )

      // RemoveAll clears all tracked content, but keeps the sentinels in place.
      commandBus.writer.onNext(RemoveAll)
      expectChildren(
        "after RemoveAll:",
        // no children
      )

      // Commands keep working after a full clear.
      commandBus.writer.onNext(Append(span4))
      expectChildren(
        "append after RemoveAll:",
        span of text4
      )

      // ReplaceAll swaps the entire contents, in order.
      commandBus.writer.onNext(ReplaceAll(div2 :: div3 :: Nil, minimizeDiff))
      expectChildren(
        "after ReplaceAll:",
        div of text2,
        div of text3
      )

      // ReplaceAll with an empty seq is equivalent to RemoveAll.
      commandBus.writer.onNext(ReplaceAll(Nil, minimizeDiff))
      expectChildren(
        "after empty ReplaceAll:",
        // no children
      )

      // Still functional after an empty ReplaceAll.
      commandBus.writer.onNext(Append(span0))
      expectChildren(
        "append after empty ReplaceAll:",
        span of text0
      )

      commandBus.writer.onNext(Append(span1))
      commandBus.writer.onNext(Append(div2))
      expectChildren(
        "built up again:",
        span of text0,
        span of text1,
        div of text2
      )

      // ReplaceAll may include nodes that are currently rendered (span0, span1 here): they are
      // placed in the new order next to the new nodes (whether they're re-mounted depends on
      // `minimizeDiff` – see the ReplaceAll lifecycle tests below). So this keeps span1 & span0
      // (reordered), drops div2, and adds a fresh div3.
      commandBus.writer.onNext(ReplaceAll(span1 :: div3 :: span0 :: Nil, minimizeDiff))
      expectChildren(
        "after ReplaceAll reusing rendered nodes:",
        span of text1,
        div of text3,
        span of text0
      )

      def expectChildren(clue: String, childRules: Rule*): Unit = {
        withClue(clue) {
          val first: Rule = "Hello"
          val last: Rule = div of "World"
          val rules: immutable.Seq[Rule] = first +: (sentinel: Rule) +: childRules :+ (sentinel: Rule) :+ last
          expectNode(div.of(rules: _*))
        }
      }
    }
  }

  it("ReplaceAll(minimizeDiff = true) keeps the nodes that stay mounted, and unmounts the leaving nodes before mounting new ones") {
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    val x = tracker.createDiv("x")
    val y = tracker.createDiv("y")
    tracker.clear()

    val commandBus = new EventBus[CollectionCommand[Node]]
    val el = div(
      "Hello",
      children.command <-- commandBus.events,
      div("World")
    )

    withClue("initial:") {
      mount(el)
      commandBus.emit(Append(a))
      commandBus.emit(Append(b))
      commandBus.emit(Append(c))
      expectNode(div.of("Hello", sentinel, div of "a", div of "b", div of "c", sentinel, div of "World"))
      tracker
        .assertEvents(
          _.mounted("a"),
          _.mounted("b"),
          _.mounted("c")
        )
        .clear()
    }

    withClue("ReplaceAll(c, x, a): b unmounts, then x mounts; a and c are kept and reordered:") {
      commandBus.emit(ReplaceAll(c :: x :: a :: Nil, minimizeDiff = true))
      expectNode(div.of("Hello", sentinel, div of "c", div of "x", div of "a", sentinel, div of "World"))
      tracker
        .assertEvents(
          _.unmounted("b"),
          _.mounted("x")
        )
        .clear()
    }

    withClue("the kept nodes are tracked as usual: Remove works on them:") {
      commandBus.emit(Remove(a))
      expectNode(div.of("Hello", sentinel, div of "c", div of "x", sentinel, div of "World"))
      tracker
        .assertEvents(
          _.unmounted("a")
        )
        .clear()
    }

    withClue("Append still lands at the end of the span:") {
      commandBus.emit(Append(y))
      expectNode(div.of("Hello", sentinel, div of "c", div of "x", div of "y", sentinel, div of "World"))
      tracker
        .assertEvents(
          _.mounted("y")
        )
        .clear()
    }

    withClue("RemoveAll reaches both kept and new nodes:") {
      commandBus.emit(RemoveAll)
      expectNode(div.of("Hello", sentinel, sentinel, div of "World"))
      tracker
        .assertEvents(
          _.unmounted("c"),
          _.unmounted("x"),
          _.unmounted("y")
        )
        .clear()
    }
  }

  it("ReplaceAll(minimizeDiff = true) does not move the kept nodes that are already in the right place") {
    // Moving a DOM node has side effects even without re-mounting (e.g. it loses focus, and
    // resets iframes), so the nodes that don't need to move are left untouched.
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    val x = tracker.createDiv("x")
    tracker.clear()

    val commandBus = new EventBus[CollectionCommand[Node]]
    val el = div(children.command <-- commandBus.events)

    mount(el)
    commandBus.emit(Append(a))
    commandBus.emit(Append(b))
    commandBus.emit(Append(c))
    tracker.clear()

    // Records every DOM insertion / removal under `el`, including moves (a removal + an insertion).
    val observer = new dom.MutationObserver((_, _) => ())
    observer.observe(el.ref, new dom.MutationObserverInit { childList = true })
    def takeMutatedNodes(): List[String] = {
      observer.takeRecords().toList.flatMap { record =>
        record.removedNodes.toList.map(n => s"removed:${n.textContent}") ++
          record.addedNodes.toList.map(n => s"added:${n.textContent}")
      }
    }

    withClue("ReplaceAll with the same nodes in the same order: no DOM changes at all:") {
      commandBus.emit(ReplaceAll(a :: b :: c :: Nil, minimizeDiff = true))
      expectNode(div.of(sentinel, div of "a", div of "b", div of "c", sentinel))
      assert(takeMutatedNodes() == Nil)
      tracker.assertNoEvents.clear()
    }

    withClue("ReplaceAll(a, x, c): b is removed and x is added, but a and c are not moved:") {
      commandBus.emit(ReplaceAll(a :: x :: c :: Nil, minimizeDiff = true))
      expectNode(div.of(sentinel, div of "a", div of "x", div of "c", sentinel))
      assert(takeMutatedNodes() == List("removed:b", "added:x"))
      tracker
        .assertEvents(
          _.unmounted("b"),
          _.mounted("x")
        )
        .clear()
    }

    observer.disconnect()
  }

  it("ReplaceAll(minimizeDiff = false) removes all current nodes, then inserts the new ones, re-mounting any overlap") {
    val tracker = createEventTracker()
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    val x = tracker.createDiv("x")
    tracker.clear()

    val commandBus = new EventBus[CollectionCommand[Node]]
    val el = div(
      "Hello",
      children.command <-- commandBus.events,
      div("World")
    )

    withClue("initial:") {
      mount(el)
      commandBus.emit(Append(a))
      commandBus.emit(Append(b))
      commandBus.emit(Append(c))
      expectNode(div.of("Hello", sentinel, div of "a", div of "b", div of "c", sentinel, div of "World"))
      tracker
        .assertEvents(
          _.mounted("a"),
          _.mounted("b"),
          _.mounted("c")
        )
        .clear()
    }

    withClue("ReplaceAll(c, x, a): everything unmounts first, then the new list mounts in order:") {
      commandBus.emit(ReplaceAll(c :: x :: a :: Nil, minimizeDiff = false))
      expectNode(div.of("Hello", sentinel, div of "c", div of "x", div of "a", sentinel, div of "World"))
      tracker
        .assertEvents(
          _.unmounted("a"),
          _.unmounted("b"),
          _.unmounted("c"),
          _.mounted("c"),
          _.mounted("x"),
          _.mounted("a")
        )
        .clear()
    }

    withClue("the new nodes are tracked as usual: RemoveAll reaches them:") {
      commandBus.emit(RemoveAll)
      expectNode(div.of("Hello", sentinel, sentinel, div of "World"))
      tracker
        .assertEvents(
          _.unmounted("c"),
          _.unmounted("x"),
          _.unmounted("a")
        )
        .clear()
    }
  }

  // https://github.com/raquo/Laminar/issues/195
  it("does not drift the append position when Append fails") {
    withCollectedAirstreamErrors { errors =>
      val commandBus = new EventBus[CollectionCommand[Node]]

      val spanA = span(text0)
      val spanB = span(text1)
      val spanC = div(text2)

      val el = div(
        "Hello",
        children.command <-- commandBus.events,
        div("World")
      )

      mount(el)
      expectChildren(clue = "initial:")()

      commandBus.writer.onNext(Append(spanA))
      expectChildren(clue = "after append A:")(
        span of text0
      )

      commandBus.writer.onNext(Append(spanB))
      expectChildren(clue = "after append B:")(
        span of text0,
        span of text1
      )

      // Appending el to itself throws a HierarchyRequestError DOMException,
      // so insertChildAtIndex returns false and nothing is inserted.
      commandBus.writer.onNext(Append(el))
      expectChildren(clue = "after failed self-append:")(
        span of text0,
        span of text1
      )

      // A failed append must not shift where the NEXT append lands. With the trailing
      // sentinel there is no node count to drift: Append always inserts right before the
      // trailing sentinel, so spanC lands before div("World"), not after it.
      commandBus.writer.onNext(Append(spanC))
      expectChildren(clue = "after append C:")(
        span of text0,
        span of text1,
        div of text2
      )

      assertEquals(errors.size, 1)
      assert(errors.head.isInstanceOf[DomError])

      errors.clear()

      def expectChildren(clue: String)(childRules: Rule*): Unit = {
        withClue(clue) {
          val first: Rule = "Hello"
          val last: Rule = div of "World"
          val rules: immutable.Seq[Rule] = first +: (sentinel: Rule) +: childRules :+ (sentinel: Rule) :+ last
          expectNode(div.of(rules: _*))
        }
      }
    }
  }

  // White-box companion to #195: a command whose DOM op throws or no-ops must not record its
  // node in contentMap, else the map accumulates phantom entries for nodes never in our span.
  it("does not leave phantom contentMap entries after a failed or no-op DOM write") {
    withCollectedAirstreamErrors { errors =>
      val commandBus = new EventBus[CollectionCommand[Node]]
      val owner = new TestableOwner

      val span0 = span(text0)
      val span1 = span(text1)
      val span2 = span(text2)
      val span3 = span(text3)
      val otherParent = div()

      val el = div()
      mount(el)

      // Drive the command inserter over a hand-built context so we can inspect its contentMap.
      val sentinelNode = new SentinelNode
      DomApi.appendChild(parent = el, owner = el, child = sentinelNode, slotName = js.undefined)
      val ctx = InsertContext.unsafeMakeReservedSpotContext(sentinelNode, initialParentNode = el, initialSlotName = js.undefined)
      val inserter = children.command <-- commandBus.events
      inserter.unsafeRenderInContext(ctx, owner)

      withClue("failed insert (appending el into its own span throws):") {
        commandBus.writer.onNext(Append(span0))
        commandBus.writer.onNext(Append(el))
        assertEquals(errors.size, 1)
        assert(errors.head.isInstanceOf[DomError])
        expectNode(el.ref, div of (sentinel, span of text0, sentinel))
        assert(ctx.contentMap.has(span0.ref)) // accepted node is tracked
        assert(!ctx.contentMap.has(el.ref)) // rejected node is not
        errors.clear()
      }

      withClue("failed Replace (old node stolen away first):") {
        commandBus.writer.onNext(Append(span1))
        assert(ctx.contentMap.has(span1.ref))
        // Steal span1 into another parent, so replaceChild can no longer find it here.
        DomApi.appendChild(parent = otherParent, owner = otherParent, child = span1, slotName = js.undefined)
        commandBus.writer.onNext(Replace(span1, span2))
        expectNode(el.ref, div of (sentinel, span of text0, sentinel))
        assert(!ctx.contentMap.has(span2.ref)) // never inserted -> never tracked
        assert(!ctx.contentMap.has(span1.ref)) // stolen old node -> we drop our stale claim
        assert(span1.ref.parentNode == otherParent.ref) // thief keeps it
        // span2 had nowhere to go, which is likely a mistake, so it's reported.
        assertEquals(errors.size, 1)
        assertEquals(
          errors.head.getMessage,
          "NotOwnContent: CollectionCommand.Replace(`span`, `span`): old node not found in this inserter, so the new node was not inserted"
        )
        errors.clear()
      }

      withClue("no-op Remove (node stolen away first):") {
        commandBus.writer.onNext(Append(span3))
        assert(ctx.contentMap.has(span3.ref))
        // Steal span3 away; the Remove below then no-ops in the DOM.
        DomApi.appendChild(parent = otherParent, owner = otherParent, child = span3, slotName = js.undefined)
        commandBus.writer.onNext(Remove(span3))
        assert(!ctx.contentMap.has(span3.ref)) // no longer ours -> dropped
        assert(span3.ref.parentNode == otherParent.ref) // thief undisturbed
        assertEquals(errors.size, 0)
      }
    }
  }

  it("Insert resolves a negative index from the end and clamps out-of-range indices into the span") {
    // Insert's index addresses a slot within the command's own span. A negative index counts
    // from the end (-1 = before the last node); any index outside [0, size] is clamped, so the
    // node always lands inside the span (0 prepends, size appends) rather than escaping past a
    // sentinel into a sibling's territory. An out-of-range index also reports an unhandled
    // error, since it signals a likely mistake in the caller's index math.
    val commandBus = new EventBus[CollectionCommand[Node]]

    val spanA = span(text0)
    val spanB = span(text1)
    val spanC = span(text2)
    val x = div(text3)

    val el = div(
      "Hello",
      children.command <-- commandBus.events,
      div("World")
    )

    mount(el)

    commandBus.writer.onNext(Append(spanA))
    commandBus.writer.onNext(Append(spanB))
    commandBus.writer.onNext(Append(spanC))
    expectChildren("built up [a, b, c]:", span of text0, span of text1, span of text2)

    // -- positive indices --

    commandBus.writer.onNext(Insert(x, atIndex = 0))
    expectChildren("index 0 prepends:", div of text3, span of text0, span of text1, span of text2)
    commandBus.writer.onNext(Remove(x))

    commandBus.writer.onNext(Insert(x, atIndex = 1))
    expectChildren("index 1 lands before the 2nd node:", span of text0, div of text3, span of text1, span of text2)
    commandBus.writer.onNext(Remove(x))

    commandBus.writer.onNext(Insert(x, atIndex = 3))
    expectChildren("index 3 (== size) appends:", span of text0, span of text1, span of text2, div of text3)
    commandBus.writer.onNext(Remove(x))

    withCollectedAirstreamErrors { errors =>
      commandBus.writer.onNext(Insert(x, atIndex = 99))
      assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
      assertEquals(
        errors.head.getMessage,
        "IndexOutOfBounds: CollectionCommand.Insert(`div`, atIndex = 99): index is out of bounds by 96, clamped to the end of the span"
      )
    }
    expectChildren("index past the end clamps to append:", span of text0, span of text1, span of text2, div of text3)
    commandBus.writer.onNext(Remove(x))

    // -- negative indices count from the end --

    commandBus.writer.onNext(Insert(x, atIndex = -1))
    expectChildren("index -1 lands before the last node:", span of text0, span of text1, div of text3, span of text2)
    commandBus.writer.onNext(Remove(x))

    commandBus.writer.onNext(Insert(x, atIndex = -2))
    expectChildren("index -2 lands before the 2nd-to-last node:", span of text0, div of text3, span of text1, span of text2)
    commandBus.writer.onNext(Remove(x))

    commandBus.writer.onNext(Insert(x, atIndex = -3))
    expectChildren("index -3 (== -size) prepends:", div of text3, span of text0, span of text1, span of text2)
    commandBus.writer.onNext(Remove(x))

    withCollectedAirstreamErrors { errors =>
      commandBus.writer.onNext(Insert(x, atIndex = -99))
      assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
      assert(errors.head.isInstanceOf[DomError])
    }
    expectChildren("index below -size clamps to prepend:", div of text3, span of text0, span of text1, span of text2)
    commandBus.writer.onNext(Remove(x))

    expectChildren("span is back to [a, b, c] after all inserts + removals:", span of text0, span of text1, span of text2)

    def expectChildren(clue: String, childRules: Rule*): Unit = {
      withClue(clue) {
        val first: Rule = "Hello"
        val last: Rule = div of "World"
        val rules: immutable.Seq[Rule] = first +: (sentinel: Rule) +: childRules :+ (sentinel: Rule) :+ last
        expectNode(div.of(rules: _*))
      }
    }
  }

  it("Insert at Int.MinValue clamps to the start of a populated span and reports an error") {
    val commandBus = EventBus[CollectionCommand[Node]]()
    val el = div(
      "Hello",
      children.command <-- commandBus.events,
      div("World")
    )

    mount(el)
    commandBus.writer.onNext(Append(span(text0)))
    commandBus.writer.onNext(Append(span(text1)))

    withCollectedAirstreamErrors { errors =>
      commandBus.writer.onNext(Insert(div(text2), atIndex = Int.MinValue))
      expectNode(div.of("Hello", sentinel, div of text2, span of text0, span of text1, sentinel, div of "World"))
      assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
      assert(errors.head.isInstanceOf[DomError])
    }
  }

  it("Insert at Int.MinValue stays inside an empty span and reports an error") {
    val commandBus = EventBus[CollectionCommand[Node]]()
    val el = div(
      "Hello",
      children.command <-- commandBus.events,
      div("World")
    )

    mount(el)

    withCollectedAirstreamErrors { errors =>
      commandBus.writer.onNext(Insert(div(text0), atIndex = Int.MinValue))
      expectNode(div.of("Hello", sentinel, div of text0, sentinel, div of "World"))
      assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
      assert(errors.head.isInstanceOf[DomError])
    }
  }

  it("Insert into an empty command span always lands the single node inside the span") {
    val commandBus = new EventBus[CollectionCommand[Node]]
    val x = div(text0)

    val el = div(
      "Hello",
      children.command <-- commandBus.events,
      div("World")
    )

    mount(el)
    expectChildren("empty span:")

    // A large positive index clamps to append; on an empty span that is also the front.
    withCollectedAirstreamErrors { errors =>
      commandBus.writer.onNext(Insert(x, atIndex = 99))
      assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
      assert(errors.head.isInstanceOf[DomError])
    }
    expectChildren("index past the end on an empty span:", div of text0)
    commandBus.writer.onNext(Remove(x))
    expectChildren("empty again:")

    // A negative index clamps to prepend on an empty span too.
    withCollectedAirstreamErrors { errors =>
      commandBus.writer.onNext(Insert(x, atIndex = -5))
      assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
      assert(errors.head.isInstanceOf[DomError])
    }
    expectChildren("negative index on an empty span:", div of text0)

    def expectChildren(clue: String, childRules: Rule*): Unit = {
      withClue(clue) {
        val first: Rule = "Hello"
        val last: Rule = div of "World"
        val rules: immutable.Seq[Rule] = first +: (sentinel: Rule) +: childRules :+ (sentinel: Rule) :+ last
        expectNode(div.of(rules: _*))
      }
    }
  }

  it("an out-of-range command Insert lands inside the span, so RemoveAll reaches it and outer reconciliation is not blocked") {
    // A `children.command <--` nested as an item of an enclosing `children <--` list must keep
    // every node it inserts between its own sentinels, even for an out-of-range Insert index.
    // Otherwise the node would escape into the enclosing list, where RemoveAll couldn't reach it
    // and the enclosing list's own reconciliation would trip over an untracked stray node.
    val tracker = createEventTracker()
    val e = tracker.createSpan("E")
    tracker.clear()
    val bus = EventBus[CollectionCommand[Node]]()
    val cmd: Inserter = children.command <-- bus.events
    val items = Var[List[Inserter]](List(cmd, e))
    val host = div(children <-- items.signal)

    withClue("command span holds `a`, followed by E in the enclosing list:") {
      mount(host)
      bus.emit(CollectionCommand.Append(tracker.createDiv("a")))
      tracker.assertEvents(_.mounted("E"), _.elementCreated("a"), _.mounted("a")).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", sentinel, span of "E", sentinel))
    }

    withClue("Insert at index 3 into a 1-node span clamps to append inside the span, not after E:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Insert(tracker.createDiv("n"), atIndex = 3))
        assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
        assert(errors.head.isInstanceOf[DomError])
      }
      tracker.assertEvents(_.elementCreated("n"), _.mounted("n")).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", div of "n", sentinel, span of "E", sentinel))
    }

    withClue("RemoveAll reaches every node the command inserted:") {
      bus.emit(CollectionCommand.RemoveAll)
      tracker.assertEvents(_.unmounted("a"), _.unmounted("n")).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, span of "E", sentinel))
    }

    withClue("the enclosing list keeps reconciling normally afterwards:") {
      withCollectedAirstreamErrors { errors =>
        items.set(List(cmd))
        items.set(Nil)
        assert(errors.isEmpty, s"enclosing list reported: ${errors.mkString("; ")}")
      }
      tracker.assertEvents(_.unmounted("E")).clear()
      expectNode(div.of(sentinel, sentinel))
    }
  }

  it("clearing a command span after an out-of-range Insert leaves the enclosing list able to remove its own items") {
    // Companion to the containment test above: verify the full clear + outer-removal lifecycle,
    // confirming every inserted node (including the clamped one) unmounts and nothing is orphaned.
    val tracker = createEventTracker()
    val e = tracker.createSpan("E")
    tracker.clear()
    val bus = EventBus[CollectionCommand[Node]]()
    val cmd: Inserter = children.command <-- bus.events
    val items = Var[List[Inserter]](List(cmd, e))

    withClue("command span holds `a`, followed by E in the enclosing list:") {
      mount(div(children <-- items.signal))
      bus.emit(CollectionCommand.Append(tracker.createDiv("a")))
      tracker.assertEvents(
        _.mounted("E"),
        _.elementCreated("a"),
        _.mounted("a")
      ).clear()
      expectNode(div.of(sentinel, sentinel, div of "a", sentinel, span of "E", sentinel))
    }

    withClue("Insert at index 2, clear the command span, then drop E:") {
      withCollectedAirstreamErrors { errors =>
        bus.emit(CollectionCommand.Insert(tracker.createDiv("n"), atIndex = 2))
        assert(errors.size == 1, s"out-of-range Insert should report one error, got: ${errors.mkString("; ")}")
        assert(errors.head.isInstanceOf[DomError])
      }
      tracker.assertEvents(
        _.elementCreated("n"),
        _.mounted("n")
      ).clear()
      bus.emit(CollectionCommand.RemoveAll)
      withCollectedAirstreamErrors { errors =>
        items.set(List(cmd))
        assert(errors.isEmpty, s"enclosing list reported: ${errors.mkString("; ")}")
      }
      tracker.assertEvents(
        _.unmounted("a"),
        _.unmounted("n"),
        _.unmounted("E")
      ).clear()
      expectNode(div.of(sentinel, sentinel, sentinel, sentinel))
    }

    withClue("removing the empty command group leaves no orphaned nodes:") {
      items.set(Nil)
      tracker.assertNoEvents.clear()
      expectNode(div.of(sentinel, sentinel))
    }
  }
}
