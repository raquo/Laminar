package com.raquo.laminar.tests

import com.raquo.airstream.ownership.{DynamicOwner, DynamicSubscription}
import com.raquo.airstream.ownership.DynamicOwner.ActivationState
import com.raquo.laminar.api.L._
import com.raquo.laminar.nodes.RootNode
import com.raquo.laminar.utils.{EventTracker, UnitSpec}
import org.scalajs.dom

/** Redundant, conflicting and re-entrant `mount()` / `unmount()` calls. Redundant ones
  * are reported as unhandled errors and do nothing else, conflicting ones throw.
  */
class RootNodeSpec extends UnitSpec {

  /** Fully active, i.e. not activating or deactivating */
  private def assertActive(owner: DynamicOwner): Unit = {
    assert(owner.activationState.isInstanceOf[ActivationState.Active])
  }

  private def assertInactive(owner: DynamicOwner): Unit = {
    assertEquals(owner.activationState, ActivationState.Inactive)
  }

  /** Renders into its own container, together with another element after it, so that we
    * can check that the element is not moved.
    *
    * @param onMount Can't use `root` on the first render, it's not initialized yet.
    */
  private class Fixture(
    onMount: Fixture => Unit = _ => (),
    onUnmount: Fixture => Unit = _ => ()
  ) {

    val tracker: EventTracker = createEventTracker()

    val container: dom.Element = dom.document.createElement("div")

    val el: Div = div(
      onMountUnmountCallback(
        mount = _ => onMount(this),
        unmount = _ => onUnmount(this)
      ),
      tracker.createSpan("inner")
    )

    dom.document.body.appendChild(container)

    val root: RootNode = render(container, el)

    render(container, span("after"))

    def owner: String = root.dynamicOwner.toString

    def assertMounted(isFirst: Boolean): Unit = {
      val expectedEl = div of (span of "inner")
      val expectedAfter = span of "after"
      expectNode(
        container,
        if (isFirst) div of (expectedEl, expectedAfter) else div of (expectedAfter, expectedEl)
      )
      assertActive(root.dynamicOwner)
      assertActive(el.dynamicOwner)
    }

    def assertUnmounted(): Unit = {
      expectNode(container, div of (span of "after"))
      assertInactive(root.dynamicOwner)
      assertInactive(el.dynamicOwner)
    }

    /** `mount()` appends to the container, so the element ends up last */
    def assertMounts(): Unit = {
      assertEquals(root.mount(), true)
      tracker.assertEvents(_.mounted("inner")).clear()
      assertMounted(isFirst = false)
    }

    /** A normal unmount and mount, without any errors */
    def assertStillWorks(): Unit = {
      withClue("unmount:") {
        assertEquals(root.unmount(), true)
        tracker.assertEvents(_.unmounted("inner")).clear()
        assertUnmounted()
      }
      withClue("mount again:") {
        assertMounts()
      }
    }
  }

  it("mount() of a mounted root is reported, and does not move the element") {
    val f = new Fixture
    f.tracker.clear()
    f.assertMounted(isFirst = true)

    // --

    assertEquals(f.root.mount(), false)
    assertUnhandledErrors(s"Can not activate ${f.owner}: it is already active")
    f.tracker.assertEvents()
    f.assertMounted(isFirst = true)

    // --

    f.assertStillWorks()
  }

  it("unmount() of an unmounted root is reported, and does nothing else") {
    val f = new Fixture
    f.tracker.clear()

    // --

    assertEquals(f.root.unmount(), true)
    f.tracker.assertEvents(_.unmounted("inner")).clear()
    f.assertUnmounted()
    assertUnhandledErrors()

    // --

    assertEquals(f.root.unmount(), false)
    assertUnhandledErrors(s"Can not deactivate ${f.owner}: it is not active")
    f.tracker.assertEvents()
    f.assertUnmounted()

    // --

    f.assertMounts()
    f.assertStillWorks()
  }

  it("unmount() of an unmounted root does not remove its element from another root") {
    val f = new Fixture
    f.root.unmount()
    f.tracker.clear()

    val otherRoot = render(f.container, f.el)
    f.tracker.assertEvents(_.mounted("inner")).clear()

    // --

    assertEquals(f.root.unmount(), false)
    assertUnhandledErrors(s"Can not deactivate ${f.owner}: it is not active")
    f.tracker.assertEvents()
    assertEquals(f.el.ref.parentNode, f.container)
    assertActive(f.el.dynamicOwner)

    // --

    assertEquals(otherRoot.unmount(), true)
    f.tracker.assertEvents(_.unmounted("inner"))
    f.assertUnmounted()
  }

  it("unmount() from an unmount hook is reported, and does not interrupt the outer unmount()") {
    var isNested = true
    val f = new Fixture(onUnmount = f =>
      if (isNested) {
        assertEquals(f.root.unmount(), false)
        // Hooks run before the element is removed
        assertEquals(f.el.ref.parentNode, f.container)
      }
    )
    f.tracker.clear()

    // --

    assertEquals(f.root.unmount(), true)
    assertUnhandledErrors(s"Can not deactivate ${f.owner}: it is already deactivating")
    f.tracker.assertEvents(_.unmounted("inner")).clear()
    f.assertUnmounted()

    // --

    isNested = false
    f.assertMounts()
    f.assertStillWorks()
  }

  it("mount() from an unmount hook is refused") {
    var isNested = true
    val f = new Fixture(onUnmount = f =>
      if (isNested) {
        val _ = f.root.mount()
      }
    )
    f.tracker.clear()

    // --

    assertEquals(f.root.unmount(), true)
    assertUnhandledErrors(s"Can not activate ${f.owner}: it is currently deactivating")
    f.tracker.assertEvents(_.unmounted("inner")).clear()
    f.assertUnmounted()

    // --

    isNested = false
    f.assertMounts()
    f.assertStillWorks()
  }

  it("mount() from a mount hook is reported, and does not interrupt the outer mount()") {
    var isNested = false
    val f = new Fixture(onMount = f =>
      if (isNested) {
        assertEquals(f.root.mount(), false)
      }
    )
    f.root.unmount()
    f.tracker.clear()

    // --

    isNested = true
    assertEquals(f.root.mount(), true)
    assertUnhandledErrors(s"Can not activate ${f.owner}: it is already active")
    f.tracker.assertEvents(_.mounted("inner")).clear()
    f.assertMounted(isFirst = false)

    // --

    isNested = false
    f.assertStillWorks()
  }

  // The root is already active when it mounts its child, so `unmount()` isn't
  // refused. The child is unmounted when it's done mounting.
  it("unmount() from a mount hook") {
    var isNested = false
    var isInDomOnMount = false
    val f = new Fixture(onMount = f => {
      isInDomOnMount = f.el.ref.parentNode == f.container
      if (isNested) {
        assertEquals(f.root.unmount(), true)
        assertEquals(f.el.ref.parentNode, null)
      }
    })
    f.root.unmount()
    f.tracker.clear()

    // --

    isNested = true
    assertEquals(f.root.mount(), false)
    f.tracker.assertEvents(
      _.mounted("inner"), // mounted after `unmount()`
      _.unmounted("inner")
    ).clear()
    f.assertUnmounted()

    // --

    isNested = false
    isInDomOnMount = false
    f.assertMounts()
    assertEquals(isInDomOnMount, true)

    // --

    f.assertStillWorks()
    assertEquals(isInDomOnMount, true)
  }

  it("unmount() and then mount() from a mount hook") {
    var isNested = false
    val f = new Fixture(onMount = f => {
      if (isNested) {
        isNested = false
        assertEquals(f.root.unmount(), true)
        assertEquals(f.root.mount(), true)
        assertEquals(f.el.ref.parentNode, f.container)
      }
    })
    f.root.unmount()
    f.tracker.clear()

    // --

    isNested = true
    assertEquals(f.root.mount(), true)
    assertUnhandledErrors()
    f.tracker.assertEvents(_.mounted("inner")).clear() // only once
    f.assertMounted(isFirst = false)

    // --

    f.assertStillWorks()
    assertUnhandledErrors()
  }

  it("element can be rendered into another root from its own mount hook") {
    var isNested = false
    var maybeNewRoot: Option[RootNode] = None
    val newContainer = dom.document.createElement("div")
    dom.document.body.appendChild(newContainer)
    val f = new Fixture(onMount = f => {
      if (isNested) {
        isNested = false
        maybeNewRoot = Some(render(newContainer, f.el))
      }
    })
    f.root.unmount()
    f.tracker.clear()

    // --

    isNested = true
    f.root.mount()
    assertUnhandledErrors()
    f.tracker.assertEvents(_.mounted("inner")).clear() // only once
    val newRoot = maybeNewRoot.get
    assertActive(newRoot.dynamicOwner)
    assertActive(f.el.dynamicOwner)
    expectNode(newContainer, div of (div of (span of "inner")))
    expectNode(f.container, div of (span of "after"))

    // -- The original root has no effect on the element

    assertEquals(f.root.unmount(), false) // there was nothing to remove
    assertUnhandledErrors()
    f.tracker.assertEvents()
    assertActive(f.el.dynamicOwner)
    expectNode(newContainer, div of (div of (span of "inner")))

    // --

    assertEquals(newRoot.unmount(), true)
    f.tracker.assertEvents(_.unmounted("inner")).clear()
    assertInactive(f.el.dynamicOwner)
    assertUnhandledErrors()
  }

  it("unmount() while the root is activating is refused") {
    var isNested = false
    val f = new Fixture
    // This runs before the child is mounted
    DynamicSubscription.subscribeCallback(
      f.root.dynamicOwner,
      _ =>
        if (isNested) {
          val _ = f.root.unmount()
        }
    )
    f.root.unmount()
    f.tracker.clear()

    // --

    isNested = true
    assertEquals(f.root.mount(), true)
    assertUnhandledErrors(s"Can not deactivate ${f.owner}: it is currently activating")
    f.tracker.assertEvents(_.mounted("inner")).clear()
    f.assertMounted(isFirst = false)

    // --

    isNested = false
    f.assertStillWorks()
  }

  it("unmount() by an observer of an event emitted on start, during mount()") {
    var isNested = false
    val f = new Fixture(onMount = f => {
      // Checks every mount, including those after the nested `unmount()`
      assertEquals(f.el.ref.parentNode, f.container)
    })
    f.root.unmount()
    f.el.amend(
      EventStream.fromValue(()) --> { _ =>
        if (isNested) {
          f.assertMounted(isFirst = false)
          assertEquals(f.root.unmount(), true)
          f.assertUnmounted()
        }
      }
    )
    f.tracker.clear()

    // --

    isNested = true
    assertEquals(f.root.mount(), false) // not mounted anymore
    assertUnhandledErrors()
    f.tracker.assertEvents(
      _.mounted("inner"),
      _.unmounted("inner")
    ).clear()
    f.assertUnmounted()

    // --

    isNested = false
    f.assertMounts()
    f.assertStillWorks()
    assertUnhandledErrors()
  }

  it("unmount() and mount() by an observer of an event emitted on start, during mount()") {
    var isNested = false
    val f = new Fixture
    f.root.unmount()
    f.el.amend(
      EventStream.fromValue(()) --> { _ =>
        if (isNested) {
          isNested = false
          assertEquals(f.root.unmount(), true)
          assertEquals(f.root.mount(), true)
        }
      }
    )
    f.tracker.clear()

    // --

    isNested = true
    assertEquals(f.root.mount(), true)
    assertUnhandledErrors()
    f.tracker.assertEvents(
      _.mounted("inner"),
      _.unmounted("inner"),
      _.mounted("inner")
    ).clear()
    f.assertMounted(isFirst = false)

    // --

    f.assertStillWorks()
    assertUnhandledErrors()
  }

  it("mount() by an observer of an event emitted on start, during unmount()") {
    var isNested = true
    val f = new Fixture(onUnmount = f =>
      if (isNested) {
        val _ = EventStream.fromValue(()).foreach { _ =>
          f.assertUnmounted() // including from the DOM
          assertEquals(f.root.mount(), true)
        }(using unsafeWindowOwner)
      }
    )
    f.tracker.clear()

    // --

    assertEquals(f.root.unmount(), false) // mounted again
    assertUnhandledErrors()
    f.tracker.assertEvents(
      _.unmounted("inner"),
      _.mounted("inner")
    ).clear()
    f.assertMounted(isFirst = false)

    // --

    isNested = false
    f.assertStillWorks()
    assertUnhandledErrors()
  }

  it("observer of an event emitted by an unmount hook can render the element into a new root") {
    var isNested = true
    val bus = new EventBus[Unit]
    val f = new Fixture(onUnmount = _ => if (isNested) bus.emit(()))
    var maybeNewRoot: Option[RootNode] = None
    bus.events.foreach { _ =>
      isNested = false
      f.assertUnmounted() // including from the DOM
      maybeNewRoot = Some(render(f.container, f.el))
    }(using unsafeWindowOwner)
    f.tracker.clear()

    // --

    assertEquals(f.root.unmount(), true)
    assertUnhandledErrors()
    f.tracker.assertEvents(
      _.unmounted("inner"),
      _.mounted("inner")
    ).clear()
    val newRoot = maybeNewRoot.get
    assertInactive(f.root.dynamicOwner)
    assertActive(newRoot.dynamicOwner)
    assertActive(f.el.dynamicOwner)
    assertEquals(f.el.ref.parentNode, f.container)

    // --

    assertEquals(newRoot.unmount(), true)
    f.tracker.assertEvents(_.unmounted("inner")).clear()
    f.assertUnmounted()
    assertUnhandledErrors()
  }
}
