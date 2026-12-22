package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.{CollectionCommand, Inserter}
import com.raquo.laminar.utils.UnitSpec

/** An unmount hook can move a later sibling out of a list during teardown. */
class InserterSiblingMoveSpec extends UnitSpec {

  it("REFERENCE: clearing [A, C, B] leaves B in its new parent when A moves it") {
    clearList(moveLast = true)
  }

  it("clearing [A, B, C] leaves B in its new parent when A moves it") {
    clearList()
  }

  it("clearing [A, B, C] leaves B outside the list when A appends it to the same parent") {
    clearList(sameParent = true)
  }

  it("clearing a list resumes after a nested group whose unmount hook moves the next sibling") {
    clearList(nested = true)
  }

  private def clearList(
    moveLast: Boolean = false,
    sameParent: Boolean = false,
    nested: Boolean = false
  ): Unit = {
    val tracker = createEventTracker()
    val overlay = div()
    val items = new EventBus[List[Inserter]]
    val host = div(children <-- items.events, "end")
    val dest = if (sameParent) host else overlay
    val b = tracker.createSpan("B")
    val a = tracker.createSpan("A", onUnmountCallback(_ => dest.amend(b)))
    val c = tracker.createSpan("C")
    tracker.clear()

    mount(div(host, overlay))
    val first: Inserter = if (nested) child <-- Val(a) else a
    items.emit(if (moveLast) List(first, c, b) else List(first, b, c))
    tracker.assertEvents(
      _.mounted("A"),
      _.mounted(if (moveLast) "C" else "B"),
      _.mounted(if (moveLast) "B" else "C")
    ).clear()

    // --

    items.emit(Nil)
    tracker.assertEvents(
      _.unmounted("A"),
      _.unmounted("C")
    ).clear()
    if (sameParent) {
      expectNode(div.of(div.of(sentinel, sentinel, "end", span of "B"), div.of()))
    } else {
      expectNode(div.of(div.of(sentinel, sentinel, "end"), div.of(span of "B")))
    }

    // --

    unmount()
    tracker.assertEvents(_.unmounted("B")).clear()
  }

  it("RemoveAll continues past a sibling moved by an unmount hook") {
    val tracker = createEventTracker()
    val overlay = div()
    val commands = new EventBus[CollectionCommand[HtmlElement]]
    val b = tracker.createSpan("B")
    val a = tracker.createSpan("A", onUnmountCallback(_ => overlay.amend(b)))
    val c = tracker.createSpan("C")
    tracker.clear()

    mount(div(children.command <-- commands.events, overlay))
    commands.emit(CollectionCommand.ReplaceAll(List(a, b, c), minimizeDiff = false))
    tracker.assertEvents(
      _.mounted("A"),
      _.mounted("B"),
      _.mounted("C")
    ).clear()

    // --

    commands.emit(CollectionCommand.RemoveAll)
    tracker.assertEvents(
      _.unmounted("A"),
      _.unmounted("C")
    ).clear()
    expectNode(div.of(sentinel, sentinel, div.of(span of "B")))
  }

  it("a list reclaims a wanted sibling after an earlier unmount hook moved it") {
    val tracker = createEventTracker()
    val overlay = div()
    val b = tracker.createSpan("B")
    val a = tracker.createSpan("A", onUnmountCallback(_ => overlay.amend(b)))
    val c = tracker.createSpan("C")
    val items = Var(List(a, b, c))
    tracker.clear()

    mount(div(children <-- items.signal, overlay))
    tracker.assertEvents(
      _.mounted("A"),
      _.mounted("B"),
      _.mounted("C")
    ).clear()

    // --

    items.set(List(b, c))
    tracker.assertEvents(_.unmounted("A")).clear()
    expectNode(div.of(sentinel, span of "B", span of "C", sentinel, div.of()))
  }

  it("removing a group skips its kept items when an unmount hook moves its next sibling") {
    val tracker = createEventTracker()
    val overlay = div()
    val b = tracker.createSpan("B")
    val a = tracker.createSpan("A", onUnmountCallback(_ => overlay.amend(b)))
    val c = tracker.createSpan("C")
    val k = tracker.createSpan("K")
    val items = Var(List[Inserter](children <-- Val(List(k, a)), b, c))
    tracker.clear()

    mount(div(children <-- items.signal, overlay))
    tracker.assertEvents(
      _.mounted("K"),
      _.mounted("A"),
      _.mounted("B"),
      _.mounted("C")
    ).clear()

    // --

    items.set(List(c, k))
    tracker.assertEvents(_.unmounted("A")).clear()
    expectNode(div.of(sentinel, span of "C", span of "K", sentinel, div.of(span of "B")))
  }
}
