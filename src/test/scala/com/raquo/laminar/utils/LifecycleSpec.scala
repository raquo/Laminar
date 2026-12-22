package com.raquo.laminar.utils

import com.raquo.airstream.ownership.{DynamicSubscription, Subscription}
import com.raquo.domtestutils.matching.{ExpectedNode, Rule}
import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.CollectionCommand
import com.raquo.laminar.nodes.ReactiveElement

/** Base class for tests of what users' mount and unmount hooks can and can't do.
  *
  * The same hook can be called from different code paths, depending on how its element is
  * rendered, so use [[Placements.all]] to run the same test for all of them.
  */
abstract class LifecycleSpec extends UnitSpec {

  /** A way to render an element between two siblings, and to remove it from there.
    *
    * @param removesSiblings Whether the siblings are unmounted together with the element.
    * @param render          (before, el, after, isShown) => host element
    * @param expectShown     (before, maybeEl, after) => host element's nodes.
    *                        `maybeEl` is empty if `el` was moved elsewhere.
    * @param expectHidden    (before, after) => host element's nodes
    */
  protected class Placement(
    val name: String,
    val removesSiblings: Boolean = false
  )(
    val render: (HtmlElement, HtmlElement, HtmlElement, Var[Boolean]) => HtmlElement
  )(
    expectShown: (ExpectedNode, Option[ExpectedNode], ExpectedNode) => List[ExpectedNode],
    expectHidden: (ExpectedNode, ExpectedNode) => List[ExpectedNode]
  ) {

    def expectedHost(
      isShown: Boolean,
      before: ExpectedNode,
      maybeEl: Option[ExpectedNode],
      after: ExpectedNode
    ): ExpectedNode = {
      Placements.divOf(if (isShown) expectShown(before, maybeEl, after) else expectHidden(before, after))
    }
  }

  protected object Placements {

    /** The element is rendered by an inserter, which adds and removes only that element */
    val inserters: List[Placement] = List(
      new Placement("child.maybe <--")(
        render = (before, el, after, isShown) =>
          div(
            before,
            child.maybe <-- isShown.signal.map(if (_) Some(el) else None),
            after
          )
      )(
        expectShown = (before, maybeEl, after) => List(before, sentinel) ++ maybeEl ++ List(after),
        expectHidden = (before, after) => List(before, sentinel, emptyCommentNode, after)
      ),
      new Placement("child <--")(
        render = (before, el, after, isShown) => {
          val replacement = span("replacement")
          div(
            before,
            child <-- isShown.signal.map(if (_) el else replacement),
            after
          )
        }
      )(
        expectShown = (before, maybeEl, after) => List(before, sentinel) ++ maybeEl ++ List(after),
        expectHidden = (before, after) => List(before, sentinel, span of "replacement", after)
      ),
      new Placement("children <--")(
        render = (before, el, after, isShown) =>
          div(children <-- isShown.signal.map(if (_) List(before, el, after) else List(before, after)))
      )(
        expectShown = (before, maybeEl, after) => List(sentinel, before) ++ maybeEl ++ List(after, sentinel),
        expectHidden = (before, after) => List(sentinel, before, after, sentinel)
      ),
      new Placement("children.command <--")(
        render = (before, el, after, isShown) => {
          val initialItems = if (isShown.now()) List(before, el, after) else List(before, after)
          div(
            children.command <-- EventStream.merge[CollectionCommand[HtmlElement]](
              EventStream.fromValue(CollectionCommand.ReplaceAll(initialItems, minimizeDiff = true)),
              isShown.signal.updates.map { show =>
                if (show) CollectionCommand.Insert(el, atIndex = 1) else CollectionCommand.Remove(el)
              }
            )
          )
        }
      )(
        expectShown = (before, maybeEl, after) => List(sentinel, before) ++ maybeEl ++ List(after, sentinel),
        expectHidden = (before, after) => List(sentinel, before, after, sentinel)
      )
    )

    /** The element is a static child of a parent element, which comes and goes. */
    val staticChild: Placement = new Placement("static parent", removesSiblings = true)(
      render = (before, el, after, isShown) => {
        val parent = div(
          before,
          el,
          after
        )
        div(child.maybe <-- isShown.signal.map(if (_) Some(parent) else None))
      }
    )(
      expectShown = (before, maybeEl, after) => List(sentinel, divOf(List(before) ++ maybeEl ++ List(after))),
      expectHidden = (_, _) => List(sentinel, emptyCommentNode)
    )

    val all: List[Placement] = inserters :+ staticChild

    def divOf(nodes: List[ExpectedNode]): ExpectedNode = {
      div.of(nodes.map(node => node: Rule): _*)
    }
  }

  /** `el` is rendered with the given `placement`, next to an unrelated `target` element.
    *
    * `el` logs when it mounts and unmounts, receives events from `bus`, and contains a
    * child element, `inner`. The subscription and the child come after `elMods`, so they
    * show whether whatever happens in `elMods` affects the rest of the element.
    */
  protected class PlacementFixture(
    val placement: Placement,
    isShownInitially: Boolean = true
  )(
    elMods: Modifier[HtmlElement]*
  ) {

    type Event = EventTracker.Match.type => String

    val tracker: EventTracker = createEventTracker()

    val bus: EventBus[Int] = new EventBus[Int]

    val isShown: Var[Boolean] = Var(isShownInitially)

    val el: HtmlElement = tracker
      .createDiv("el")
      .amend(elMods: _*)
      .amend(
        tracker.receive("el", bus.events),
        tracker.createSpan("inner")
      )

    val target: HtmlElement = div("target")

    val root: HtmlElement = div(
      placement.render(
        tracker.createSpan("before"),
        el,
        tracker.createSpan("after"),
        isShown
      ),
      target
    )

    tracker.clear()

    // -- Expected DOM --

    val expectedEl: ExpectedNode = div.of("el", span of "inner")

    /** `el` is shown in its usual place. */
    def expectShown(): Unit = {
      expectNode(expectedRoot(isShown = true, maybeEl = Some(expectedEl)))
    }

    def expectHidden(): Unit = {
      expectNode(expectedRoot(isShown = false))
    }

    /** `el` is in `target` instead of its usual place. */
    def expectInTarget(isShown: Boolean): Unit = {
      expectNode(expectedRoot(isShown, target = div.of("target", expectedEl)))
    }

    /** @param maybeEl `el`, if it's in its usual place */
    def expectedRoot(
      isShown: Boolean,
      maybeEl: Option[ExpectedNode] = None,
      target: ExpectedNode = div of "target"
    ): ExpectedNode = {
      div.of(
        placement.expectedHost(isShown, span of "before", maybeEl, span of "after"),
        target
      )
    }

    // -- Expected events --

    /** Asserts `el`'s events when it's added, and that its siblings mount only if they
      * were added too.
      */
    def assertMountEvents(elEvents: Event*): Unit = {
      assertEventsWithSiblings(id => _.mounted(id), elEvents)
    }

    /** Asserts `el`'s events when it's removed, and that its siblings unmount only if
      * they were removed too.
      */
    def assertUnmountEvents(elEvents: Event*): Unit = {
      assertEventsWithSiblings(id => _.unmounted(id), elEvents)
    }

    /** Asserts that `el`'s subscription is active (exactly once), or isn't. */
    def assertReceivesEvents(isActive: Boolean): Unit = {
      bus.emit(1)
      if (isActive) {
        tracker.assertEvents(_.received("el", 1)).clear()
      } else {
        tracker.assertNoEvents
      }
      assertEquals(ReactiveElement.isActive(el), isActive)
    }

    private def assertEventsWithSiblings(siblingEvent: String => Event, elEvents: Seq[Event]): Unit = {
      val events = if (placement.removesSiblings) {
        siblingEvent("before") +: elEvents :+ siblingEvent("after")
      } else {
        elEvents
      }
      tracker.assertEvents(events: _*).clear()
    }
  }

  /** Runs `hook` when `element` is about to unmount, but only once, ever. */
  protected def bindOneTimeUnmountHook(element: HtmlElement)(hook: => Unit): Unit = {
    lazy val sub: DynamicSubscription = ReactiveElement.bindSubscriptionUnsafe(element) { ctx =>
      new Subscription(ctx.owner, cleanup = () => {
        sub.kill()
        hook
      })
    }
    val _ = sub
  }

  /** Runs `hook` when `element` mounts, but only once, ever. `element` must not be
    * mounted yet.
    */
  protected def bindOneTimeMountHook(element: HtmlElement)(hook: => Unit): Unit = {
    lazy val sub: DynamicSubscription = ReactiveElement.bindCallback(element) { _ =>
      sub.kill()
      hook
    }
    val _ = sub
  }
}
