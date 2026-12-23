package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.nodes.DetachedRoot
import com.raquo.laminar.utils.{EventTracker, UnitSpec}

/** Manual activation of elements with `renderDetached`, on their own or in a parent. */
class DetachedRootSpec extends UnitSpec {

  it("node lifecycle - activateNow = false") {

    val nameVar = Var("world")

    val root = renderDetached(
      div("hello", text <-- nameVar),
      activateNow = false
    )

    expectNode(
      root.node.ref,
      div of ("hello", sentinel)
    )

    // --

    assertEquals(root.isActive, false)

    root.activate()

    expectNode(
      root.node.ref,
      div of ("hello", sentinel, "world")
    )

    assertEquals(root.isActive, true)

    // --

    root.deactivate()

    nameVar.set("ignored-name")

    expectNode(
      root.node.ref,
      div of ("hello", sentinel, "world")
    )

    assertEquals(root.isActive, false)
  }

  it("node lifecycle - activateNow = true") {

    val nameVar = Var("world")

    val root = renderDetached(
      div("hello", text <-- nameVar),
      activateNow = true
    )

    expectNode(
      root.node.ref,
      div of ("hello", sentinel, "world")
    )

    assertEquals(root.isActive, true)

    // --

    nameVar.set("you")

    expectNode(
      root.node.ref,
      div of ("hello", sentinel, "you")
    )

    // --

    root.deactivate()

    nameVar.set("ignored-name")

    expectNode(
      root.node.ref,
      div of ("hello", sentinel, "you")
    )
  }

  it("repeated activate() and deactivate() are reported") {
    val tracker = createEventTracker()
    val root = renderDetached(
      div(tracker.createSpan("inner")),
      activateNow = false
    )
    val owner = root.node.dynamicOwner.toString
    tracker.clear()

    // --

    root.deactivate()
    assertUnhandledErrors(s"Can not deactivate $owner: it is not active")
    tracker.assertEvents()
    assertEquals(root.isActive, false)

    // --

    root.activate()
    tracker.assertEvents(_.mounted("inner")).clear()
    assertUnhandledErrors()

    // --

    root.activate()
    assertUnhandledErrors(s"Can not activate $owner: it is already active")
    tracker.assertEvents()
    assertEquals(root.isActive, true)

    // --

    root.deactivate()
    tracker.assertEvents(_.unmounted("inner")).clear()
    assertUnhandledErrors()
    assertEquals(root.isActive, false)
  }

  // -- Placing an active detached element into a normal parent --

  /** An active detached element, and a normal parent for it, with another child */
  private class PlacedFixture {

    val tracker: EventTracker = createEventTracker()

    val bus: EventBus[Int] = new EventBus

    val detached: DetachedRoot[Span] = renderDetached(
      tracker.createSpan("detached", tracker.receive("detached", bus.events)),
      activateNow = true
    )

    val parent: Div = div(
      tracker.createSpan("sibling", tracker.receive("sibling", bus.events))
    )

    val owner: String = detached.node.dynamicOwner.toString

    /** Both elements are in the DOM, and active exactly once.
      *
      * @param isRemounted Whether "detached" was started by its parent, after "sibling",
      *                    rather than manually, before "sibling". They receive events in
      *                    this order.
      */
    def assertBothWork(isRemounted: Boolean): Unit = {
      expectNode(div of (span of "sibling", span of "detached"))
      assertEquals(detached.isActive, true)
      bus.emit(1)
      if (isRemounted) {
        tracker.assertEvents(
          _.received("sibling", 1),
          _.received("detached", 1)
        )
      } else {
        tracker.assertEvents(
          _.received("detached", 1),
          _.received("sibling", 1)
        )
      }
      tracker.clear()
    }

    def assertBothStopped(): Unit = {
      assertEquals(detached.isActive, false)
      bus.emit(1)
      tracker.assertEvents()
    }

    /** From here on, the element follows the lifecycle of its parent, like any other */
    def assertFollowsParent(): Unit = {
      withClue("unmount parent:") {
        assertEquals(root.unmount(), true)
        assertUnhandledErrors()
        tracker.assertEvents(
          _.unmounted("sibling"),
          _.unmounted("detached")
        ).clear()
        assertBothStopped()
      }
      withClue("mount parent again:") {
        assertEquals(root.mount(), true)
        assertUnhandledErrors()
        tracker.assertEvents(
          _.mounted("sibling"),
          _.mounted("detached")
        ).clear()
        assertBothWork(isRemounted = true)
      }
    }

    def assertDeactivateAfterUnmountIsReported(): Unit = {
      withClue("deactivate() after unmount:") {
        assertEquals(root.unmount(), true)
        assertUnhandledErrors()
        tracker.clear()
        // --
        detached.deactivate()
        assertUnhandledErrors(s"Can not deactivate $owner: it is not active")
        tracker.assertEvents()
        assertBothStopped()
        // --
        assertEquals(root.mount(), true)
        assertUnhandledErrors()
        tracker.clear()
        assertBothWork(isRemounted = true)
      }
    }
  }

  it("active element placed into a mounted parent: reported, then follows the parent") {
    val f = new PlacedFixture
    mount(f.parent)
    f.tracker.clear()

    // --

    f.parent.amend(f.detached.node)
    assertUnhandledErrors(s"Can not activate ${f.owner}: it is already active")
    f.tracker.assertEvents() // not mounted twice
    f.assertBothWork(isRemounted = false)

    // --

    f.assertFollowsParent()
    f.assertDeactivateAfterUnmountIsReported()
  }

  it("active element placed into an unmounted parent: reported when the parent is mounted") {
    val f = new PlacedFixture
    f.tracker.clear()

    // --

    f.parent.amend(f.detached.node)
    assertUnhandledErrors()
    f.tracker.assertEvents()
    assertEquals(f.detached.isActive, true)

    // --

    mount(f.parent)
    assertUnhandledErrors(s"Can not activate ${f.owner}: it is already active")
    f.tracker.assertEvents(_.mounted("sibling")).clear() // not mounted twice
    f.assertBothWork(isRemounted = false)

    // --

    f.assertFollowsParent()
    f.assertDeactivateAfterUnmountIsReported()
  }

  it("element deactivated while its parent is mounted: stops until the next mount") {
    val f = new PlacedFixture
    mount(f.parent)
    f.parent.amend(f.detached.node)
    assertUnhandledErrors(s"Can not activate ${f.owner}: it is already active")
    f.tracker.clear()

    // --

    f.detached.deactivate()
    assertUnhandledErrors()
    f.tracker.assertEvents(_.unmounted("detached")).clear()
    assertEquals(f.detached.isActive, false)
    expectNode(div of (span of "sibling", span of "detached"))

    f.bus.emit(1)
    f.tracker.assertEvents(_.received("sibling", 1)).clear()

    // --

    // The parent tries to stop the element too, but it's already stopped
    assertEquals(root.unmount(), true)
    assertUnhandledErrors(s"Can not deactivate ${f.owner}: it is not active")
    f.tracker.assertEvents(_.unmounted("sibling")).clear()
    f.assertBothStopped()

    // --

    assertEquals(root.mount(), true)
    assertUnhandledErrors()
    f.tracker.assertEvents(
      _.mounted("sibling"),
      _.mounted("detached")
    ).clear()
    f.assertBothWork(isRemounted = true)
    f.assertFollowsParent()
  }
}
