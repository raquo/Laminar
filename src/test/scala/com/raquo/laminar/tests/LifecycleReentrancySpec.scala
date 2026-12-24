package com.raquo.laminar.tests

import com.raquo.airstream.ownership.DynamicOwner.ActivationState
import com.raquo.laminar.api.L._
import com.raquo.laminar.nodes.{ChildNode, DetachedRoot, ReactiveElement}
import com.raquo.laminar.utils.{EventTracker, LifecycleSpec}
import org.scalajs.dom

import scala.util.{Failure, Success, Try}

/** Users' mount and unmount hooks can unsubscribe themselves, and move or remove their
  * own element, while Laminar is in the middle of mounting or unmounting it.
  *
  * Either it works, or it's refused with an error. Either way, other elements still
  * mount and unmount as usual, and the element itself can be mounted again. Known bugs
  * and limitations are labelled as such.
  */
class LifecycleReentrancySpec extends LifecycleSpec {

  private val refusedMoveError: String =
    "Unable to activate TransferableSubscription, or transfer it to an active owner, " +
      "from inside its own deactivate() callback."

  private val ownerChangeInProgressError: String =
    "Unable to change owner of TransferableSubscription while another setOwner or clearOwner call is in progress."

  // -- One-time hooks, i.e. those that kill their own subscription --

  Placements.all.foreach { placement =>

    it(s"one-time unmount hook runs once – via ${placement.name}") {
      lazy val f: PlacementFixture = new PlacementFixture(placement)(
        Modifier[HtmlElement](bindOneTimeUnmountHook(_) {
          val _ = f.tracker.logRaw("hook")
        })
      )
      mount(f.root)
      f.tracker.clear()

      withClue("remove el:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.rawEvent("hook"),
          _.unmounted("inner")
        )
        f.expectHidden()
        f.assertReceivesEvents(isActive = false)
      }

      withClue("show el again:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.mounted("inner")
        )
        f.expectShown()
        f.assertReceivesEvents(isActive = true)
      }

      withClue("remove el again – the hook is not called:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        f.expectHidden()
        f.assertReceivesEvents(isActive = false)
        assertUnhandledErrors()
      }
    }
  }

  it("one-time mount hook that runs first can set up the element") {
    val tracker = createEventTracker()
    val bus = new EventBus[Int]
    val valueVar = Var("initial")
    val el = input(typ := "text")
    bindOneTimeMountHook(el) {
      tracker.logRaw("hook")
      val _ = el.amend(
        // This puts its event listener before the element's other subscriptions
        controlled(
          value <-- valueVar,
          onInput.mapToValue --> valueVar
        )
      )
    }
    el.amend(
      tracker.receive("first", bus.events),
      tracker.receive("last", bus.events)
    )
    val app = div(
      el,
      tracker.createSpan("sibling")
    )
    tracker.clear()

    def simulateInput(newValue: String): Unit = {
      el.ref.value = newValue
      val _ = el.ref.dispatchEvent(new dom.Event("input", new dom.EventInit { bubbles = true }))
    }

    def assertAllActive(): Unit = {
      bus.emit(1)
      tracker.assertEvents(
        _.received("first", 1),
        _.received("last", 1)
      ).clear()
      simulateInput("typed")
      assertEquals(valueVar.now(), "typed")
      valueVar.set("reset")
      assertEquals(el.ref.value, "reset")
    }

    withClue("mount:") {
      mount(app)
      tracker.assertEvents(
        _.rawEvent("hook"),
        _.mounted("sibling")
      ).clear()
      assertEquals(el.ref.value, "initial")
      assertAllActive()
    }

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(_.unmounted("sibling")).clear()
      bus.emit(2)
      tracker.assertNoEvents
      simulateInput("ignored")
      assertEquals(valueVar.now(), "reset")
    }

    withClue("remount – the hook is not called:") {
      mount(app)
      tracker.assertEvents(_.mounted("sibling")).clear()
      assertAllActive()
      assertUnhandledErrors()
    }
  }

  // -- Changing the parent's children from a child's hook, while it's (un)mounting --

  // #Note: For moving to an element that is already mounted, from own mount hook, see
  //  "Moving an element to a mounted element from its own mount hook" below.

  it("first child moves itself and the next child to an element that mounts later") {
    val tracker = createEventTracker()
    val target = div("target")
    lazy val a: Div = tracker.createDiv("a", onMountCallback { _ =>
      if (!a.ref.parentNode.isSameNode(target.ref)) {
        val _ = target.amend(a, b)
      }
    })
    lazy val b: Div = tracker.createDiv("b")
    val app = div(
      div(
        "parent",
        a,
        b,
        tracker.createDiv("c"),
        tracker.createDiv("d")
      ),
      target
    )
    tracker.clear()

    val expectedApp = div.of(
      div.of("parent", div of "c", div of "d"),
      div.of("target", div of "a", div of "b")
    )

    withClue("mount:") {
      mount(app)
      tracker.assertEvents(
        _.mounted("a"), // moves a and b
        _.unmounted("a"), // target is not mounted yet
        _.mounted("c"),
        _.mounted("d"),
        _.mounted("a"), // in target
        _.mounted("b")
      ).clear()
      expectNode(expectedApp)
    }

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("c"),
        _.unmounted("d"),
        _.unmounted("a"),
        _.unmounted("b")
      ).clear()
    }

    withClue("remount:") {
      mount(app)
      tracker.assertEvents(
        _.mounted("c"),
        _.mounted("d"),
        _.mounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(expectedApp)
      assertUnhandledErrors()
    }
  }

  it("second child removes itself, and the children before and after it") {
    val tracker = createEventTracker()
    lazy val parent: Div = div(
      a,
      b,
      c,
      tracker.createDiv("d"),
      tracker.createDiv("e")
    )
    lazy val a: Div = tracker.createDiv("a")
    lazy val b: Div = tracker.createDiv("b", onMountCallback { _ =>
      List(a, b, c).foreach { child =>
        assert(DomApi.removeChild(parent, child))
      }
    })
    lazy val c: Div = tracker.createDiv("c")
    val app = div(
      parent,
      tracker.createDiv("sibling")
    )
    tracker.clear()

    val expectedApp = div.of(div.of(div of "d", div of "e"), div of "sibling")

    withClue("mount:") {
      mount(app)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b"), // removes a, b and c
        _.unmounted("a"),
        _.unmounted("b"),
        _.mounted("d"),
        _.mounted("e"),
        _.mounted("sibling")
      ).clear()
      expectNode(expectedApp)
    }

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("d"),
        _.unmounted("e"),
        _.unmounted("sibling")
      ).clear()
    }

    withClue("remount:") {
      mount(app)
      tracker.assertEvents(
        _.mounted("d"),
        _.mounted("e"),
        _.mounted("sibling")
      ).clear()
      expectNode(expectedApp)
      assertUnhandledErrors()
    }
  }

  it("first child removes itself and the next child in its unmount hook") {
    val tracker = createEventTracker()
    lazy val parent: Div = div(
      a,
      b,
      tracker.createDiv("c"),
      tracker.createDiv("d")
    )
    lazy val a: Div = tracker.createDiv("a", onUnmountCallback { _ =>
      List(a, b).foreach { child =>
        DomApi.removeChild(parent, child)
      }
    })
    lazy val b: Div = tracker.createDiv("b")
    val app = div(
      parent,
      tracker.createDiv("sibling")
    )
    mount(app)
    tracker.clear()

    withClue("unmount – every child unmounts once:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("a"), // removes a and b
        _.unmounted("b"),
        _.unmounted("c"),
        _.unmounted("d"),
        _.unmounted("sibling")
      ).clear()
      assertEquals(List(app, parent, a, b).exists(ReactiveElement.isActive), false)
    }

    withClue("remount – a and b are not there anymore:") {
      mount(app)
      tracker.assertEvents(
        _.mounted("c"),
        _.mounted("d"),
        _.mounted("sibling")
      ).clear()
      expectNode(div.of(div.of(div of "c", div of "d"), div of "sibling"))
    }

    withClue("a and b can be used again:") {
      parent.amend(
        a,
        b
      )
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b")
      ).clear()
      expectNode(
        div.of(div.of(div of "c", div of "d", div of "a", div of "b"), div of "sibling")
      )
      assertUnhandledErrors()
    }
  }

  // -- Moving to a mounted element from own unmount hook. This is refused. --

  // The element can't be mounted while it's unmounting. So the hook gets an error, and the
  // element stays in its place, for whatever is unmounting it to handle as usual.

  for {
    placement <- Placements.all
    isCaught <- List(true, false)
  } {
    val suffix = if (isCaught) "hook catches the error" else "hook doesn't catch the error"

    it(s"moving to a mounted element from own unmount hook is refused – via ${placement.name}, $suffix") {
      lazy val f: PlacementFixture = new PlacementFixture(placement)(
        onUnmountCallback { (el: HtmlElement) =>
          if (isCaught) {
            Try(f.target.amend(el)) match {
              case Success(_) => f.tracker.logRaw("moved")
              case Failure(err) => f.tracker.logRaw(s"refused:${err.getMessage}")
            }
          } else {
            f.target.amend(el)
            f.tracker.logRaw("after-move") // Not reached: the error interrupts the hook
          }
        }
      )
      mount(f.root)
      f.tracker.clear()

      withClue("remove el – it's unmounted completely:") {
        f.isShown.set(false)

        if (isCaught) {
          f.assertUnmountEvents(
            _.unmounted("el"),
            _.rawEvent(s"refused:$refusedMoveError"),
            _.unmounted("inner")
          )
        } else {
          f.assertUnmountEvents(
            _.unmounted("el"),
            _.unmounted("inner")
          )
        }
        f.assertReceivesEvents(isActive = false)

        assertUnhandledErrors((if (isCaught) Nil else List(refusedMoveError)): _*)
        f.expectHidden()
      }

      withClue("show el again – it's mounted:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.mounted("inner")
        )
        f.assertReceivesEvents(isActive = true)
        f.expectShown()
      }

      withClue("move el to target, outside of the hook – it stays mounted:") {
        f.target.amend(f.el)
        f.tracker.assertNoEvents
        f.expectInTarget(isShown = true)
        f.assertReceivesEvents(isActive = true)
      }

      withClue("remove el from its original place – it's not there anymore:") {
        f.isShown.set(false)
        f.assertUnmountEvents()
        f.expectInTarget(isShown = false)
        f.assertReceivesEvents(isActive = true)
        assertUnhandledErrors()
      }
    }
  }

  Placements.all.foreach { placement =>

    it(s"after moving to a mounted element was refused, the same move works outside of the hook – via ${placement.name}") {
      lazy val f: PlacementFixture = new PlacementFixture(placement)(
        onUnmountCallback { (el: HtmlElement) =>
          val _ = f.target.amend(el)
        }
      )
      mount(f.root)
      f.isShown.set(false)
      assertUnhandledErrors(refusedMoveError)
      f.tracker.clear()

      withClue("move el to target:") {
        f.target.amend(f.el)
        f.tracker.assertEvents(
          _.mounted("el"),
          _.mounted("inner")
        ).clear()
        f.assertReceivesEvents(isActive = true)
        f.expectInTarget(isShown = false)
      }

      if (placement == Placements.staticChild) {
        withClue("show and hide the original place – el is not in there anymore:") {
          f.isShown.set(true)
          f.assertMountEvents()
          f.isShown.set(false)
          f.assertUnmountEvents()
          f.assertReceivesEvents(isActive = true)
          f.expectInTarget(isShown = false)
          assertUnhandledErrors()
        }
      } else {
        withClue("show el in its original place – it moves there, and stays mounted:") {
          f.isShown.set(true)
          f.tracker.assertNoEvents
          f.assertReceivesEvents(isActive = true)
          f.expectShown()
          assertUnhandledErrors()
        }

        withClue("remove el – moving it to target is refused again:") {
          f.isShown.set(false)
          f.assertUnmountEvents(
            _.unmounted("el"),
            _.unmounted("inner")
          )
          assertUnhandledErrors(refusedMoveError)
          f.assertReceivesEvents(isActive = false)
          f.expectHidden()
        }

        withClue("show el, then unmount the whole app – target is still mounted when el unmounts:") {
          f.isShown.set(true)
          unmount()
          f.tracker.clear()
          assertUnhandledErrors(refusedMoveError)
          f.assertReceivesEvents(isActive = false)
        }
      }
    }
  }

  Placements.inserters.foreach { placement =>

    // #Note: Not for a static parent. It would be unmounting too, so this is allowed.
    it(s"moving within the same mounted parent from own unmount hook is refused – via ${placement.name}") {
      val f = new PlacementFixture(placement)(
        onUnmountCallback { (el: HtmlElement) =>
          val _ = el.maybeParent.get.asInstanceOf[HtmlElement].amend(el)
        }
      )
      mount(f.root)
      f.tracker.clear()

      f.isShown.set(false)
      f.assertUnmountEvents(
        _.unmounted("el"),
        _.unmounted("inner")
      )
      assertUnhandledErrors(refusedMoveError)
      f.expectHidden()
      f.assertReceivesEvents(isActive = false)
    }
  }

  // Same for every method that places a node
  for {
    (methodName, place) <- List[(String, (Div, Span, ChildNode.Base) => Boolean)](
      "appendChild" -> { (parent, _, child) =>
        DomApi.appendChild(parent, owner = parent, child, slotName = "slot")
      },
      "insertChildBefore" -> { (parent, existing, child) =>
        DomApi.insertChildBefore(parent, owner = parent, child, existing.ref, slotName = "slot")
      },
      "insertChildAfter" -> { (parent, existing, child) =>
        DomApi.insertChildAfter(parent, owner = parent, child, existing.ref, slotName = "slot")
      },
      "insertChildAtIndex" -> { (parent, _, child) =>
        DomApi.insertChildAtIndex(parent, owner = parent, child, index = 0, slotName = "slot")
      },
      "replaceChild" -> { (parent, existing, child) =>
        DomApi.replaceChild(parent, owner = parent, oldChild = existing, newChild = child, slotName = "slot")
      }
    )
    isSameParent <- List(false, true)
  } {
    val suffix = if (isSameParent) "within the same parent" else "to another parent"

    it(s"DomApi.$methodName from own unmount hook refuses to move the element $suffix, and doesn't change the DOM") {
      val tracker = createEventTracker()
      val existing = tracker.createSpan("existing")
      val target = div("target", if (isSameParent) None else Some(existing))
      lazy val parent: Div = div(
        el,
        if (isSameParent) Some(existing) else None
      )
      lazy val el: Div = tracker.createDiv("el", onUnmountCallback { el =>
        val newParent = if (isSameParent) parent else target
        val result = Try(place(newParent, existing, el))
        val expectedError = if (isSameParent) {
          // el is asking for the same owner that `removeChild` is currently clearing
          ownerChangeInProgressError
        } else {
          refusedMoveError
        }
        assertEquals(result.failed.map(_.getMessage), Success(expectedError))
        assertEquals(el.ref.parentNode, parent.ref)
        assertEquals(el.maybeParent, Some(parent))
        assertEquals(el.ref.hasAttribute("slot"), false)
        tracker.logRaw("checked")
      })
      mount(div(parent, target))
      tracker.clear()

      assertEquals(DomApi.removeChild(parent, el), true)
      if (methodName == "replaceChild") {
        // Known limitation: `existing` is unmounted, although it's still in the DOM
        tracker.assertEvents(
          _.unmounted("el"),
          _.unmounted("existing"),
          _.rawEvent("checked")
        ).clear()
      } else {
        tracker.assertEvents(
          _.unmounted("el"),
          _.rawEvent("checked")
        ).clear()
      }
      assertUnhandledErrors() // We caught it in the hook
      assertEquals(el.maybeParent, None)
      expectNode(
        if (isSameParent) {
          div.of(div.of(span of "existing"), div of "target")
        } else {
          div.of(div.of(), div.of("target", span of "existing"))
        }
      )
    }
  }

  it("moving the parent element to a mounted element from a child's unmount hook is refused") {
    val tracker = createEventTracker()
    val isShown = Var(true)
    val target = div("target")
    lazy val parent: Div = tracker.createDiv(
      "parent",
      tracker.createDiv("child", onUnmountCallback { _ =>
        val _ = target.amend(parent)
      }),
      tracker.createDiv("sibling")
    )
    mount(div(
      child.maybe <-- isShown.signal.map(if (_) Some(parent) else None),
      target
    ))
    tracker.clear()

    isShown.set(false)
    tracker.assertEvents(
      _.unmounted("parent"),
      _.unmounted("child"),
      _.unmounted("sibling")
    ).clear()
    assertUnhandledErrors(refusedMoveError)
    expectNode(div.of(sentinel, emptyCommentNode, div of "target"))
  }

  it("moving an inserter to a mounted element from its content's unmount hook is refused, when the inserter's parent is unmounted") {
    val tracker = createEventTracker()
    val isShown = Var(true)
    val target = div("target")
    lazy val content: Div = tracker.createDiv("content", onUnmountCallback { _ =>
      val _ = target.amend(inserter)
    })
    lazy val inserter: Inserter = child <-- Val(content)
    val parent = div("parent", inserter)
    mount(div(
      child.maybe <-- isShown.signal.map(if (_) Some(parent) else None),
      target
    ))
    tracker.clear()

    withClue("unmount the inserter's parent:") {
      isShown.set(false)
      tracker.assertEvents(_.unmounted("content")).clear()
      assertUnhandledErrors(refusedMoveError)
      expectNode(div.of(sentinel, emptyCommentNode, div of "target"))
    }

    withClue("mount it again:") {
      isShown.set(true)
      tracker.assertEvents(_.mounted("content")).clear()
      expectNode(
        div.of(sentinel, div.of("parent", sentinel, div of "content"), div of "target")
      )
      assertUnhandledErrors()
    }

    withClue("unmount the whole app – target is still mounted when content unmounts:") {
      unmount()
      tracker.assertEvents(_.unmounted("content")).clear()
      assertUnhandledErrors(refusedMoveError)
    }
  }

  // #Note: Known limitation. The inserter itself is not unmounting, so its sentinel node is
  // moved to the target. Only then do we get to the inserter's content, which refuses to
  // move. From then on, the inserter doesn't work: its nodes are in different parents.

  it("[known limitation] child <-- breaks if it's moved from the unmount hook of the content that it's replacing") {
    val tracker = createEventTracker()
    val shownVar = Var("a")
    val target = div("target")
    val b = tracker.createDiv("b")
    val c = tracker.createDiv("c")
    lazy val a: Div = tracker.createDiv("a", onUnmountCallback { _ =>
      val _ = target.amend(inserter)
    })
    lazy val inserter: Inserter = child <-- shownVar.signal.map {
      case "a" => a
      case "b" => b
      case _ => c
    }
    mount(div(div("parent", inserter), target))
    tracker.clear()

    withClue("replace a with b – the inserter's sentinel moves, but b is in the old parent:") {
      shownVar.set("b")
      tracker.assertEvents(_.unmounted("a"), _.mounted("b")).clear()
      assertUnhandledErrors(ownerChangeInProgressError)
      expectNode(div.of(div.of("parent", div of "b"), div.of("target", sentinel)))
    }

    withClue("replace b with c – b is stuck:") {
      shownVar.set("c")
      tracker.assertNoEvents
      assertUnhandledErrors(
        "NotFoundError: Can not insert `div` into `div` after `#comment `: The child can not be found in the parent."
      )
      expectNode(div.of(div.of("parent", div of "b"), div.of("target", sentinel)))
    }

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(_.unmounted("b")).clear()
      assertUnhandledErrors()
    }
  }

  it("[known limitation] children <-- breaks if it's moved from the unmount hook of an item that it's removing") {
    val tracker = createEventTracker()
    val target = div("target")
    val b = tracker.createDiv("b")
    lazy val a: Div = tracker.createDiv("a", onUnmountCallback { _ =>
      val _ = target.amend(inserter)
    })
    lazy val itemsVar: Var[List[Div]] = Var(List(a, b))
    lazy val inserter: Inserter = children <-- itemsVar.signal
    mount(div(div("parent", inserter), target))
    tracker.clear()

    itemsVar.set(List(b))
    tracker.assertEvents(_.unmounted("a")).clear()
    assertUnhandledErrors(ownerChangeInProgressError)
    // Both sentinels have moved, but `b` is still in the old parent.
    expectNode(div.of(div.of("parent", div of "b"), div.of("target", sentinel, sentinel)))
  }

  it("[known limitation] children <-- update is interrupted if it tries to place an item from its own unmount hook") {
    // The error interrupts the update, so the inserter doesn't know about the items that it
    // has already placed, and doesn't place the items after the refused one.
    val tracker = createEventTracker()
    val isShown = Var(true)
    val target = div("target")
    val a = tracker.createDiv("a")
    val b = tracker.createDiv("b")
    lazy val itemsVar: Var[List[Div]] = Var(List(a, el, b))
    lazy val el: Div = tracker.createDiv("el", onUnmountCallback { _ =>
      val _ = target.amend(children <-- itemsVar.signal)
    })
    mount(div(
      child.maybe <-- isShown.signal.map(if (_) Some(el) else None),
      target
    ))
    tracker.clear()

    withClue("hide el – a is placed, b is not:") {
      isShown.set(false)
      tracker.assertEvents(_.unmounted("el"), _.mounted("a")).clear()
      assertUnhandledErrors(s"ObserverError: Exception: $refusedMoveError")
      expectNode(
        div.of(
          sentinel,
          emptyCommentNode,
          div.of("target", sentinel, div of "a", sentinel)
        )
      )
    }

    withClue("next update – a is not removed, it's treated as an intruder:") {
      withCollectedIntruders { intruders =>
        itemsVar.set(List(b))
        assertEquals(intruders.toList, List(a.ref))
      }
      tracker.assertEvents(_.mounted("b")).clear()
      assertUnhandledErrors()
      expectNode(
        div.of(
          sentinel,
          emptyCommentNode,
          div.of("target", sentinel, div of "b", div of "a", sentinel)
        )
      )
    }
  }

  it("[known limitation] DetachedRoot's element is moved to a mounted element from its own unmount hook, but remains unmounted") {
    // Unlike other elements, the root's element is activated and deactivated directly, not
    // by its parent, so Airstream doesn't refuse the move. It only refuses to activate the
    // element, and reports that instead of throwing, so the hook doesn't see the error.
    val tracker = createEventTracker()
    val target = div("target")
    mount(target)
    val el = tracker.createDiv("el", onUnmountCallback { (thisEl: Div) =>
      val _ = target.amend(thisEl)
      tracker.logRaw("after-move")
    })
    val detachedRoot = new DetachedRoot(el, activateNow = true)
    tracker.clear()

    detachedRoot.deactivate()
    tracker.assertEvents(_.unmounted("el"), _.rawEvent("after-move")).clear()
    assertEquals(ReactiveElement.isActive(el), false)
    expectNode(div.of("target", div of "el"))
    assertUnhandledErrors(s"Can not activate ${el.dynamicOwner}: it is currently deactivating")
  }

  it("element can move its child to a mounted element from its own unmount hook") {
    // The child has not started unmounting yet, so it just stays mounted.
    val tracker = createEventTracker()
    val isShown = Var(true)
    val target = div("target")
    val inner = tracker.createSpan("inner")
    val el = tracker.createDiv("el", onUnmountCallback { _ =>
      val _ = target.amend(inner)
    }, inner)
    mount(div(
      child.maybe <-- isShown.signal.map(if (_) Some(el) else None),
      target
    ))
    tracker.clear()

    isShown.set(false)
    tracker.assertEvents(_.unmounted("el")).clear()
    assertEquals(ReactiveElement.isActive(inner), true)
    expectNode(
      div.of(sentinel, emptyCommentNode, div.of("target", span of "inner"))
    )
    assertUnhandledErrors()
  }

  it("moving to a sibling from own unmount hook, while the whole app is unmounting, is refused") {
    val tracker = createEventTracker()
    lazy val app: Div = tracker.createDiv(
      "app",
      div(tracker.createDiv(
        "el",
        onUnmountCallback { (el: Div) =>
          val _ = target.amend(el)
        },
        tracker.createSpan("inner")
      )),
      target,
      tracker.createDiv("sibling")
    )
    lazy val target: Div = tracker.createDiv("target")
    app
    tracker.clear()

    def assertAllMounted(): Unit = {
      tracker.assertEvents(
        _.mounted("app"),
        _.mounted("el"),
        _.mounted("inner"),
        _.mounted("target"),
        _.mounted("sibling")
      ).clear()
    }

    withClue("mount:") {
      mount(app)
      assertAllMounted()
      expectNode(
        div.of("app", div.of(div.of("el", span of "inner")), div of "target", div of "sibling")
      )
    }

    def unmountAndAssertRefused(): Unit = {
      unmount()
      tracker.assertEvents(
        _.unmounted("app"),
        _.unmounted("el"), // target is still mounted at this point
        _.unmounted("inner"),
        _.unmounted("target"),
        _.unmounted("sibling")
      ).clear()
      assertUnhandledErrors(refusedMoveError)
      assertEquals(containerNode.childNodes.length, 0)
    }

    withClue("unmount:") {
      unmountAndAssertRefused()
    }

    withClue("remount:") {
      mount(app)
      assertAllMounted()
      assertUnhandledErrors()
      expectNode(
        div.of("app", div.of(div.of("el", span of "inner")), div of "target", div of "sibling")
      )
    }

    withClue("unmount again:") {
      unmountAndAssertRefused()
    }
  }

  // -- Moving an element to an unmounted element from its own unmount hook --

  it("moving to an unmounted element from own unmount hook, when a static parent is unmounted") {
    val storage = div("storage")
    val f = new PlacementFixture(Placements.staticChild)(
      onUnmountCallback { (el: HtmlElement) =>
        val _ = storage.amend(el)
      }
    )
    val expectedTarget = div.of("target", div.of("storage", f.expectedEl))
    mount(f.root)
    f.tracker.clear()

    withClue("unmount the parent – el unmounts once:") {
      f.isShown.set(false)
      f.assertUnmountEvents(
        _.unmounted("el"),
        _.unmounted("inner")
      )
      f.expectHidden()
      expectNode(storage.ref, div.of("storage", f.expectedEl))
      f.assertReceivesEvents(isActive = false)
    }

    withClue("mount storage – el mounts with it:") {
      f.target.amend(storage)
      f.tracker.assertEvents(
        _.mounted("el"),
        _.mounted("inner")
      ).clear()
      f.assertReceivesEvents(isActive = true)
      expectNode(f.expectedRoot(isShown = false, target = expectedTarget))
    }

    withClue("mount and unmount the original parent – el is not there anymore:") {
      f.isShown.set(true)
      f.assertMountEvents()
      expectNode(f.expectedRoot(isShown = true, target = expectedTarget))
      f.isShown.set(false)
      f.assertUnmountEvents()
      expectNode(f.expectedRoot(isShown = false, target = expectedTarget))
      f.assertReceivesEvents(isActive = true)
    }

    withClue("unmount storage – el unmounts with it:") {
      unmount()
      f.tracker.assertEvents(
        _.unmounted("el"),
        _.unmounted("inner")
      ).clear()
      f.assertReceivesEvents(isActive = false)
      assertUnhandledErrors()
    }
  }

  it("moving to an unmounted element, and showing it with a Var, from own unmount hook, when a static parent is unmounted") {
    val isStorageShown = Var(false)
    val storage = div("storage")
    val f = new PlacementFixture(Placements.staticChild)(
      onUnmountCallback { (el: HtmlElement) =>
        storage.amend(el)
        isStorageShown.set(true) // Doesn't take effect until the current update is done
      }
    )
    mount(div(
      f.root,
      child.maybe <-- isStorageShown.signal.map(if (_) Some(storage) else None)
    ))
    f.tracker.clear()

    withClue("unmount the parent – el unmounts, and then mounts in storage:") {
      f.isShown.set(false)
      f.tracker.assertEvents(
        _.unmounted("before"),
        _.unmounted("el"),
        _.unmounted("inner"),
        _.unmounted("after"),
        _.mounted("el"),
        _.mounted("inner")
      ).clear()
      f.assertReceivesEvents(isActive = true)
      expectNode(
        div.of(f.expectedRoot(isShown = false), sentinel, div.of("storage", f.expectedEl))
      )
      assertUnhandledErrors()
    }
  }

  it("moving to an unmounted element, and mounting it immediately, from own unmount hook, is refused") {
    lazy val f: PlacementFixture = new PlacementFixture(Placements.staticChild)(
      onUnmountCallback { (el: HtmlElement) =>
        storage.amend(el)
        val _ = f.target.amend(storage)
      }
    )
    lazy val storage: Div = f.tracker.createDiv("storage")
    val expectedRoot = f.expectedRoot(
      isShown = false,
      target = div.of("target", div.of("storage", f.expectedEl))
    )
    storage
    mount(f.root)
    f.tracker.clear()

    // #Note: Unlike when el is moved to a mounted element, storage can move, because it's not
    //  unmounting. So el ends up unmounted inside of a mounted element. This is a known
    //  limitation.
    withClue("unmount the parent – el unmounts, and is refused in storage, which mounts:") {
      f.isShown.set(false)
      f.assertUnmountEvents(
        _.unmounted("el"),
        _.mounted("storage"),
        _.unmounted("inner")
      )
      f.assertReceivesEvents(isActive = false)
      assertUnhandledErrors(refusedMoveError)
      expectNode(expectedRoot)
    }

    withClue("put storage where it already is – nothing happens:") {
      f.target.amend(storage)
      f.tracker.assertNoEvents
      f.assertReceivesEvents(isActive = false)
    }

    withClue("remount storage – el mounts with it:") {
      DomApi.removeChild(f.target, storage)
      f.target.amend(storage)
      f.tracker.assertEvents(
        _.unmounted("storage"),
        _.mounted("storage"),
        _.mounted("el"),
        _.mounted("inner")
      ).clear()
      f.assertReceivesEvents(isActive = true)
      expectNode(expectedRoot)
      assertUnhandledErrors()
    }
  }

  // -- Adding modifiers to an element from its own unmount hook --

  // #Note: The element counts as already unmounted at that point, so these modifiers only
  //  take effect on its next mount.

  for {
    placement <- Placements.all
    ignoreAlreadyMounted <- List(true, false)
    (hookName, makeHook) <- List[(String, EventTracker => Modifier[HtmlElement])](
      "onMountCallback" -> { (tracker: EventTracker) =>
        onMountCallback[HtmlElement](
          _ => { val _ = tracker.logRaw("hook-mount") },
          ignoreAlreadyMounted
        )
      },
      "onMountUnmountCallbackWithState" -> { (tracker: EventTracker) =>
        onMountUnmountCallbackWithState[HtmlElement, String](
          mount = _ => { val _ = tracker.logRaw("hook-mount"); "state" },
          unmount = (_: HtmlElement, maybeState: Option[String]) => { val _ = tracker.logRaw(s"hook-unmount:$maybeState") },
          ignoreAlreadyMounted
        )
      },
      "onMountInsert" -> { (tracker: EventTracker) =>
        onMountInsert[HtmlElement](
          _ => {
            tracker.logRaw("hook-mount")
            child.text <-- Val("inserted")
          },
          ignoreAlreadyMounted
        )
      }
    )
  } {
    it(s"$hookName(ignoreAlreadyMounted = $ignoreAlreadyMounted) added from an unmount hook runs on every mount after that – via ${placement.name}") {
      val isInsert = hookName == "onMountInsert"
      val hasUnmount = hookName == "onMountUnmountCallbackWithState"
      lazy val f: PlacementFixture = new PlacementFixture(placement)(
        Modifier[HtmlElement] { el =>
          bindOneTimeUnmountHook(el) {
            val _ = el.amend(makeHook(f.tracker))
          }
        }
      )
      mount(f.root)
      f.tracker.clear()

      withClue("remove el – the new hook does not run:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        f.expectHidden()
      }

      for (ix <- 1 to 2) {
        withClue(s"show el again #$ix:") {
          f.isShown.set(true)
          f.assertMountEvents(
            _.mounted("el"),
            _.mounted("inner"),
            _.rawEvent("hook-mount")
          )
          if (isInsert) {
            expectNode(f.expectedRoot(
              isShown = true,
              maybeEl = Some(div.of("el", span of "inner", sentinel, sentinel, "inserted"))
            ))
          } else {
            f.expectShown()
          }
        }

        withClue(s"remove el again #$ix:") {
          f.isShown.set(false)
          if (hasUnmount) {
            f.assertUnmountEvents(
              _.unmounted("el"),
              _.unmounted("inner"),
              _.rawEvent("hook-unmount:Some(state)")
            )
          } else {
            f.assertUnmountEvents(
              _.unmounted("el"),
              _.unmounted("inner")
            )
          }
          f.expectHidden()
        }
      }
      assertUnhandledErrors()
    }
  }

  Placements.all.foreach { placement =>

    it(s"subscription and child added from an unmount hook are not started until the next mount – via ${placement.name}") {
      val signal = Val(1)
      lazy val f: PlacementFixture = new PlacementFixture(placement)(
        Modifier[HtmlElement] { el =>
          bindOneTimeUnmountHook(el) {
            val _ = el.amend(
              f.tracker.receive("new-sub", signal),
              newChild
            )
          }
        }
      )
      lazy val newChild = f.tracker.createSpan("new-child")
      mount(f.root)
      val _ = newChild // create it now, so that this event is cleared too
      f.tracker.clear()

      withClue("remove el:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        f.expectHidden()
      }

      withClue("show el again:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.mounted("inner"),
          _.received("new-sub", 1),
          _.mounted("new-child")
        )
        expectNode(f.expectedRoot(
          isShown = true,
          maybeEl = Some(div.of("el", span of "inner", span of "new-child"))
        ))
      }

      withClue("remove el again:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner"),
          _.unmounted("new-child")
        )
        f.expectHidden()
        assertUnhandledErrors()
      }
    }
  }

  it("activationState tells apart mounting, mounted, unmounting and unmounted elements") {
    val tracker = createEventTracker()

    def logState(el: ReactiveElement.Base): Unit = {
      val state = ReactiveElement.activationState(el)
      val name = state match {
        case ActivationState.Inactive => "inactive"
        case ActivationState.Activating(_) => "activating"
        case ActivationState.Active(_) => "active"
        case ActivationState.Deactivating(_) => "deactivating"
      }
      val _ = tracker.logRaw(s"$name:${state.isActiveOrActivating}")
    }

    val el = div(
      onMountUnmountCallback[HtmlElement](
        mount = ctx => logState(ctx.thisNode),
        unmount = el => logState(el)
      )
    )
    logState(el)
    mount(el)
    logState(el)
    unmount()
    logState(el)

    tracker.assertEvents(
      _.rawEvent("inactive:false"),
      _.rawEvent("activating:true"),
      _.rawEvent("active:true"),
      _.rawEvent("deactivating:false"),
      _.rawEvent("inactive:false")
    )
    assertUnhandledErrors()
  }

  it("mounted element moved to a parent that is being unmounted is unmounted until the next mount") {
    val tracker = createEventTracker()
    val isShown = Var(true)
    val parent: HtmlElement = tracker.createDiv("parent")
    val oldParent = div("old")
    val el: HtmlElement = tracker.createSpan("el")
    oldParent.amend(el)
    bindOneTimeUnmountHook(parent) {
      val _ = parent.amend(el)
    }
    mount(div(
      child.maybe <-- isShown.signal.map(if (_) Some(parent) else None),
      oldParent
    ))
    tracker.clear()

    withClue("unmount the new parent:") {
      isShown.set(false)
      tracker.assertEvents(
        _.unmounted("parent"),
        _.unmounted("el")
      ).clear()
      expectNode(div.of(sentinel, emptyCommentNode, div of "old"))
    }

    withClue("mount the new parent:") {
      isShown.set(true)
      tracker.assertEvents(
        _.mounted("parent"),
        _.mounted("el")
      ).clear()
      expectNode(div.of(sentinel, div.of("parent", span of "el"), div of "old"))
      assertUnhandledErrors()
    }
  }

  it("mounted element remains mounted if the DOM refuses to move it to a parent that is being unmounted") {
    val tracker = createEventTracker()
    val isShown = Var(true)
    val parent: HtmlElement = tracker.createDiv("parent")
    val el = tracker.createSpan("el")
    val notInParent = div()
    bindOneTimeUnmountHook(parent) {
      val inserted = DomApi.insertChildBefore(
        parent = parent,
        owner = parent,
        newChild = el,
        referenceChildRef = notInParent.ref,
        slotName = ()
      )
      assertEquals(inserted, false)
    }
    mount(div(
      child.maybe <-- isShown.signal.map(if (_) Some(parent) else None),
      div("old", el)
    ))
    tracker.clear()

    isShown.set(false)
    tracker.assertEvents(_.unmounted("parent")).clear()
    assertEquals(ReactiveElement.isActive(el), true)
    assertUnhandledErrors(
      "NotFoundError: Can not insert `span` into `div` before `div`: The child can not be found in the parent."
    )
    expectNode(div.of(sentinel, emptyCommentNode, div.of("old", span of "el")))

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(_.unmounted("el")).clear()
      assertUnhandledErrors()
    }
  }

  it("moving an element that is being removed to a parent that is being unmounted is refused, and doesn't change the DOM") {
    val tracker = createEventTracker()
    val isShown = Var(true)
    val parent: HtmlElement = tracker.createDiv("parent")
    val oldParent = div("old")
    val el: HtmlElement = tracker.createSpan("el", onUnmountCallback { (thisEl: Span) =>
      Try(parent.amend(thisEl)) match {
        case Failure(err) => tracker.logRaw(err.getMessage)
        case Success(_) => tracker.logRaw("moved")
      }
      tracker.logRaw(s"in-old-parent:${thisEl.ref.parentNode eq oldParent.ref}")
    })
    oldParent.amend(el)
    bindOneTimeUnmountHook(parent) {
      assertEquals(DomApi.removeChild(parent = oldParent, child = el), true)
    }
    mount(div(
      child.maybe <-- isShown.signal.map(if (_) Some(parent) else None),
      oldParent
    ))
    tracker.clear()

    isShown.set(false)
    tracker.assertEvents(
      _.unmounted("parent"),
      _.unmounted("el"),
      _.rawEvent(ownerChangeInProgressError),
      _.rawEvent("in-old-parent:true")
    ).clear()
    assertEquals(el.maybeParent, None)
    assertEquals(parent.ref.childNodes.length, 1) // just the text
    expectNode(div.of(sentinel, emptyCommentNode, div of "old"))
    assertUnhandledErrors()
  }

  // #Note: Known limitation. If both the element and its new parent are unmounting, the
  // element's owner is updated before the move. If the DOM then refuses the move, the element
  // stays in its old place, but follows the mounting and unmounting of the new parent.

  it("[known limitation] element isn't mounted anymore if its child's unmount hook tries to put it inside that child, while the app is unmounting") {
    val tracker = createEventTracker()
    lazy val el: Div = tracker.createDiv("el", inner)
    lazy val inner: Div = tracker.createDiv("inner", onUnmountCallback { _ =>
      val _ = inner.amend(el)
    })
    val app = div(el)
    mount(app)
    tracker.clear()

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(_.unmounted("el"), _.unmounted("inner")).clear()
      assertUnhandledErrors(
        "HierarchyRequestError: Can not append `div` to `div`: The operation would yield an incorrect node tree."
      )
    }

    withClue("mount again – el and inner are in the DOM, but not mounted:") {
      mount(app)
      tracker.assertNoEvents
      assertEquals(ReactiveElement.isActive(el), false)
      assertEquals(ReactiveElement.isActive(inner), false)
      expectNode(div.of(div.of("el", div of "inner")))
      assertUnhandledErrors()
    }
  }

  it("[known limitation] element isn't unmounted with its parent, if the DOM has refused to move it elsewhere while the app was unmounting") {
    val tracker = createEventTracker()
    val notInApp = div()
    lazy val app: Div = div(parent)
    lazy val parent: Div = tracker.createDiv("parent", el)
    lazy val el: HtmlElement = tracker.createSpan("el")
    bindOneTimeUnmountHook(el) {
      val inserted = DomApi.insertChildBefore(
        parent = app,
        owner = app,
        newChild = el,
        referenceChildRef = notInApp.ref,
        slotName = ()
      )
      assertEquals(inserted, false)
    }
    mount(app)
    tracker.clear()

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(_.unmounted("parent"), _.unmounted("el")).clear()
      assertUnhandledErrors(
        "NotFoundError: Can not insert `span` into `div` before `div`: The child can not be found in the parent."
      )
    }

    withClue("mount again:") {
      mount(app)
      tracker.assertEvents(_.mounted("parent"), _.mounted("el")).clear()
    }

    withClue("remove the parent – el is still active:") {
      assertEquals(DomApi.removeChild(parent = app, child = parent), true)
      tracker.assertEvents(_.unmounted("parent")).clear()
      assertEquals(ReactiveElement.isActive(el), true)
      assertUnhandledErrors()
    }
  }

  // -- Removing an element from its own unmount hook --

  it("element removes itself in its own unmount hook, when a static parent is unmounted") {
    lazy val f: PlacementFixture = new PlacementFixture(Placements.staticChild)(
      onUnmountCallback { (el: HtmlElement) =>
        assert(DomApi.removeChild(el.maybeParent.get, el))
      }
    )
    mount(f.root)
    f.tracker.clear()

    withClue("unmount the parent – el unmounts once:") {
      f.isShown.set(false)
      f.assertUnmountEvents(
        _.unmounted("el"),
        _.unmounted("inner")
      )
      f.expectHidden()
      f.assertReceivesEvents(isActive = false)
    }

    withClue("remount the parent – el is not there anymore:") {
      f.isShown.set(true)
      f.assertMountEvents()
      expectNode(f.expectedRoot(isShown = true))
      f.assertReceivesEvents(isActive = false)
    }

    withClue("el can be used again:") {
      f.target.amend(f.el)
      f.tracker.assertEvents(
        _.mounted("el"),
        _.mounted("inner")
      ).clear()
      f.expectInTarget(isShown = true)
      f.assertReceivesEvents(isActive = true)
      assertUnhandledErrors()
    }
  }

  // If an inserter is already removing the element, its unmount hook can't remove it too, or
  // move it to an unmounted element: Airstream refuses to change its owner, before anything
  // is changed in the DOM. The hook gets an error, and the inserter's removal takes effect.
  //
  // This is why Airstream must throw here, rather than report the error and carry on, see
  // `TransferableSubscription.ensureNotKilling`.
  //
  // #Note: If the element's static parent is being unmounted instead, both are allowed.
  for {
    placement <- Placements.inserters
    isMove <- List(true, false)
  } {
    val action = if (isMove) "moving to an unmounted element" else "removing itself"

    it(s"$action from own unmount hook is refused, and nothing else is affected – via ${placement.name}") {
      val storage = div("storage")
      val f = new PlacementFixture(placement)(
        onUnmountCallback { (el: HtmlElement) =>
          val parentRef = el.ref.parentNode
          val result = Try {
            if (isMove) {
              storage.amend(el)
            } else {
              DomApi.removeChild(el.maybeParent.get, el)
            }
          }
          assert(el.ref.parentNode eq parentRef, "el should still be in its place in the DOM")
          val _ = result.get // rethrow
        }
      )
      mount(f.root)
      f.tracker.clear()

      withClue("remove el:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        assertUnhandledErrors(ownerChangeInProgressError)
        f.expectHidden()
        expectNode(storage.ref, div of "storage")
        f.assertReceivesEvents(isActive = false)
      }

      withClue("show el again:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.mounted("inner")
        )
        f.expectShown()
        f.assertReceivesEvents(isActive = true)
        assertUnhandledErrors()
      }

      withClue("remove el again:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        assertUnhandledErrors(ownerChangeInProgressError)
        f.expectHidden()
        expectNode(storage.ref, div of "storage")
        f.assertReceivesEvents(isActive = false)
      }
    }
  }

  // -- Deactivating a DetachedRoot while it's activating --

  // #Note: Not a final decision, see the DetachedRoot test with a signal observer below.

  for (isOneTimeHook <- List(false, true)) {
    val suffix = if (isOneTimeHook) " that kills its own subscription first" else ""

    it(s"deactivating a DetachedRoot from its element's mount hook$suffix is refused") {
      val tracker = createEventTracker()
      val el = div()
      lazy val root: DetachedRoot[Div] = new DetachedRoot(el, activateNow = false)

      def hook(): Unit = {
        tracker.logRaw("hook")
        val error = intercept[Exception](root.deactivate())
        assert(error.getMessage.contains("it is currently activating"), error.getMessage)
      }

      if (isOneTimeHook) {
        bindOneTimeMountHook(el)(hook())
      } else {
        el.amend(onMountCallback(_ => hook()))
      }
      el.amend(tracker.createSpan("inner"))
      tracker.clear()

      withClue("activate:") {
        root.activate()
        tracker.assertEvents(
          _.rawEvent("hook"),
          _.mounted("inner")
        ).clear()
        assertEquals(root.isActive, true)
      }

      withClue("deactivate:") {
        root.deactivate()
        tracker.assertEvents(_.unmounted("inner")).clear()
        assertEquals(root.isActive, false)
        assertUnhandledErrors()
      }
    }
  }

  // -- Unmounting an element from its own signal observer, while it's mounting --

  /** When `el` is mounted while `isAllowed` is false, it calls `unmountSelf`, from an
    * observer of the signal's initial value. Unlike events emitted on start, that value is
    * sent right away, when `el` is only partially mounted.
    *
    * @param isFirst Whether this is the first or the last subscription of `el`
    */
  private class SelfUnmountFixture(isFirst: Boolean)(unmountSelf: Div => Unit) {

    val tracker: EventTracker = createEventTracker()

    val isAllowed: Var[Boolean] = Var(false)

    private val bus = new EventBus[Int]

    val el: Div = div("el")

    locally {
      val selfUnmount = isAllowed.signal --> { isAllowed =>
        if (!isAllowed) {
          tracker.logRaw("unmount self")
          unmountSelf(el)
        }
      }
      val inner = tracker.createSpan("inner", tracker.receive("inner", bus.events))
      if (isFirst) el.amend(selfUnmount, inner) else el.amend(inner, selfUnmount)
      tracker.clear()
    }

    /** `el` mounts all of its children even if it's being unmounted
      *
      * @param isUnmounted Whether `el` is then unmounted
      */
    def assertMountEvents(isUnmounted: Boolean): Unit = {
      val mountEvents: List[EventTracker.Match.type => String] =
        if (isFirst) {
          List(_.rawEvent("unmount self"), _.mounted("inner"))
        } else {
          List(_.mounted("inner"), _.rawEvent("unmount self"))
        }
      val unmountEvents: List[EventTracker.Match.type => String] =
        if (isUnmounted) List(_.unmounted("inner")) else Nil
      tracker.assertEvents((mountEvents ++ unmountEvents): _*).clear()
    }

    def assertActive(isActive: Boolean): Unit = {
      assertEquals(ReactiveElement.isActive(el), isActive)
      bus.emit(1)
      if (isActive) {
        tracker.assertEvents(_.received("inner", 1)).clear()
      } else {
        tracker.assertEvents()
      }
    }
  }

  for (isFirst <- List(true, false)) {
    val suffix = if (isFirst) "as its first subscription" else "as its last subscription"

    // #Note: Not a final decision. This could also deactivate the element when it's done
    //  activating, like the regular elements below.
    it(s"DetachedRoot can't be deactivated from its element's signal observer, $suffix") {
      lazy val detached: DetachedRoot[Div] = renderDetached(f.el, activateNow = false)
      lazy val f: SelfUnmountFixture = new SelfUnmountFixture(isFirst)(_ => detached.deactivate())

      withClue("activate:") {
        detached.activate()
        val owner = f.el.dynamicOwner.toString
        assertUnhandledErrors(
          s"ObserverError: Exception: Can not deactivate $owner: it is currently activating"
        )
        f.assertMountEvents(isUnmounted = false)
        f.assertActive(true)
      }

      withClue("deactivate when it's done activating:") {
        detached.deactivate()
        f.tracker.assertEvents(_.unmounted("inner")).clear()
        f.assertActive(false)
        assertUnhandledErrors()
      }

      withClue("activate again, without deactivating:") {
        f.isAllowed.set(true)
        detached.activate()
        f.tracker.assertEvents(_.mounted("inner")).clear()
        f.assertActive(true)
        assertUnhandledErrors()
      }
    }

    // See also the mount hook test in `RootNodeSpec`.
    it(s"root can be unmounted from its element's signal observer, $suffix") {
      var isInDomOnMount = false
      val f = new SelfUnmountFixture(isFirst)(_ => assertEquals(root.unmount(), true))
      f.el.amend(onMountCallback(ctx => isInDomOnMount = ctx.thisNode.ref.parentNode != null))
      f.isAllowed.set(true)
      mount(f.el)
      root.unmount()
      f.isAllowed.set(false)
      f.tracker.clear()

      withClue("mount:") {
        assertEquals(root.mount(), false)
        assertUnhandledErrors()
        f.assertMountEvents(isUnmounted = true)
        f.assertActive(false)
        assertEquals(f.el.ref.parentNode, null)
      }

      withClue("mount again, without unmounting:") {
        f.isAllowed.set(true)
        isInDomOnMount = false
        assertEquals(root.mount(), true)
        assertEquals(isInDomOnMount, true)
        f.tracker.assertEvents(_.mounted("inner")).clear()
        f.assertActive(true)
        expectNode(div of ("el", span of "inner"))
        assertUnhandledErrors()
      }

      withClue("unmount and mount once more:") {
        assertEquals(root.unmount(), true)
        f.tracker.assertEvents(_.unmounted("inner")).clear()
        f.assertActive(false)
        assertEquals(root.mount(), true)
        assertEquals(isInDomOnMount, true)
        f.tracker.assertEvents(_.mounted("inner")).clear()
        f.assertActive(true)
        assertUnhandledErrors()
      }
    }

    for (isParentMounted <- List(false, true)) {
      val parentSuffix = if (isParentMounted) "in a mounted parent" else "together with its parent"

      it(s"element can hide itself from its signal observer, $suffix, when mounting $parentSuffix") {
        val isShown = Var(!isParentMounted)
        val f = new SelfUnmountFixture(isFirst)(_ => isShown.set(false))

        withClue("mount:") {
          mount(div(child.maybe <-- isShown.signal.map(Option.when(_)(f.el))))
          if (isParentMounted) {
            f.tracker.assertEvents()
            isShown.set(true)
          }
          f.assertMountEvents(isUnmounted = true)
          f.assertActive(false)
          expectNode(div of (sentinel, emptyCommentNode))
          assertUnhandledErrors()
        }

        withClue("show again, without hiding:") {
          f.isAllowed.set(true)
          isShown.set(true)
          f.tracker.assertEvents(_.mounted("inner")).clear()
          f.assertActive(true)
          expectNode(div of (sentinel, div of ("el", span of "inner")))
          assertUnhandledErrors()
        }
      }
    }

    it(s"element can move itself to an unmounted element from its signal observer, $suffix, when mounting together with its parent") {
      val storage = div()
      val f = new SelfUnmountFixture(isFirst)(el => {
        val _ = storage.amend(el)
      })
      val parent = div(f.el)

      withClue("mount:") {
        mount(parent)
        f.assertMountEvents(isUnmounted = true)
        f.assertActive(false)
        expectNode(div)
        expectNode(storage.ref, div of (div of ("el", span of "inner")))
        assertUnhandledErrors()
      }

      withClue("move back, without moving to storage:") {
        f.isAllowed.set(true)
        parent.amend(f.el)
        f.tracker.assertEvents(_.mounted("inner")).clear()
        f.assertActive(true)
        expectNode(div of (div of ("el", span of "inner")))
        assertUnhandledErrors()
      }
    }

    it(s"element can move itself to an unmounted element from its signal observer, $suffix, when mounting in a mounted parent") {
      val storage = div()
      val parent = div()
      val f = new SelfUnmountFixture(isFirst)(el => {
        val _ = storage.amend(el)
      })
      mount(parent)

      withClue("add to parent:") {
        parent.amend(f.el)
        f.assertMountEvents(isUnmounted = true)
        f.assertActive(false)
        expectNode(div)
        expectNode(storage.ref, div of (div of ("el", span of "inner")))
        assertUnhandledErrors()
      }

      withClue("unmount old parent:") {
        root.unmount()
        f.tracker.assertEvents()
        f.assertActive(false)
        assertUnhandledErrors()
      }
    }
  }

  // -- Moving an element to a mounted element from its own mount hook --
  //    E.g. an element that renders itself into a modal container

  for {
    isTargetFirst <- List(true, false)
    isParentMounted <- List(true, false)
  } {
    val targetSuffix = if (isTargetFirst) "before its parent" else "after its parent"
    val parentSuffix = if (isParentMounted) "in a mounted parent" else "together with its parent"

    it(s"element can move itself to an element $targetSuffix from its own mount hook, when mounting $parentSuffix") {
      val tracker = createEventTracker()
      val bus = new EventBus[Int]
      val target = div("target")
      val inner = tracker.createSpan("inner", tracker.receive("inner", bus.events))
      val el = div(
        "el",
        onMountCallback { ctx =>
          tracker.logRaw("move")
          val _ = target.amend(ctx.thisNode)
        },
        inner
      )
      val parent = div("parent")
      tracker.clear()

      def assertActive(isActive: Boolean): Unit = {
        assertEquals(ReactiveElement.isActive(el), isActive)
        bus.emit(1)
        if (isActive) {
          tracker.assertEvents(_.received("inner", 1)).clear()
        } else {
          tracker.assertEvents()
        }
      }

      withClue("mount:") {
        if (!isParentMounted) parent.amend(el)
        mount(if (isTargetFirst) div(target, parent) else div(parent, target))
        if (isParentMounted) {
          tracker.assertEvents()
          parent.amend(el)
        }
        if (isTargetFirst || isParentMounted) {
          // Mounted only once, and not unmounted
          tracker.assertEvents(_.rawEvent("move"), _.mounted("inner")).clear()
        } else {
          // `target` is not mounted yet when we move `el` into it, so `el` is unmounted, and
          // then it's mounted again, together with `target`. The second move does nothing.
          tracker.assertEvents(
            _.rawEvent("move"),
            _.mounted("inner"),
            _.unmounted("inner"),
            _.rawEvent("move"),
            _.mounted("inner")
          ).clear()
        }
        assertActive(true)
        expectNode(target.ref, div of ("target", div of ("el", span of "inner")))
        expectNode(parent.ref, div of "parent")
        assertUnhandledErrors()
      }

      withClue("unmount:") {
        assertEquals(root.unmount(), true)
        tracker.assertEvents(_.unmounted("inner")).clear()
        assertActive(false)
        assertUnhandledErrors()
      }

      withClue("mount again:") {
        assertEquals(root.mount(), true)
        tracker.assertEvents(_.rawEvent("move"), _.mounted("inner")).clear()
        assertActive(true)
        assertUnhandledErrors()
      }
    }
  }

  // -- Child's mount hook changes the element's parents --

  it("element moves its parent to a mounted element from its own mount hook") {
    val tracker = createEventTracker()
    val target = div("target")
    lazy val parent: Div = tracker.createDiv("parent", el, tracker.createSpan("last"))
    lazy val el: Div = tracker.createDiv("el", onMountCallback { _ =>
      val _ = target.amend(parent)
    })
    val oldPlace = div(parent)
    tracker.clear()

    withClue("mount:") {
      mount(div(target, oldPlace))
      // Mounted only once, and not unmounted
      tracker.assertEvents(
        _.mounted("parent"),
        _.mounted("el"),
        _.mounted("last")
      ).clear()
      assertEquals(ReactiveElement.isActive(parent), true)
      assertEquals(ReactiveElement.isActive(el), true)
      expectNode(
        div.of(div.of("target", div.of("parent", div of "el", span of "last")), div)
      )
      assertUnhandledErrors()
    }

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("parent"),
        _.unmounted("el"),
        _.unmounted("last")
      ).clear()
      assertUnhandledErrors()
    }
  }

  for (isParentMounted <- List(true, false)) {
    val suffix = if (isParentMounted) "in a mounted parent" else "together with its parent"

    it(s"element hides its parent from its own mount hook, when mounting $suffix") {
      val tracker = createEventTracker()
      val isShown = Var(true)
      val el = tracker.createDiv("el", onMountCallback(_ => isShown.set(false)))
      val parent = tracker.createDiv("parent")
      if (!isParentMounted) parent.amend(el)
      val last = tracker.createSpan("last")
      parent.amend(last)
      tracker.clear()

      mount(div(child.maybe <-- isShown.signal.map(if (_) Some(parent) else None)))
      if (isParentMounted) {
        tracker.assertEvents(_.mounted("parent"), _.mounted("last")).clear()
        parent.amend(el)
        tracker.assertEvents(
          _.mounted("el"),
          _.unmounted("parent"),
          _.unmounted("last"),
          _.unmounted("el")
        )
      } else {
        // The parent is only unmounted when it's done mounting
        tracker.assertEvents(
          _.mounted("parent"),
          _.mounted("el"),
          _.mounted("last"),
          _.unmounted("parent"),
          _.unmounted("el"),
          _.unmounted("last")
        )
      }
      assertEquals(ReactiveElement.isActive(parent), false)
      assertEquals(ReactiveElement.isActive(el), false)
      expectNode(div of (sentinel, emptyCommentNode))
      assertUnhandledErrors()
    }
  }

  it("element unmounts the root from its own mount hook, when it's added to a mounted parent") {
    val tracker = createEventTracker()
    val parent = tracker.createDiv("parent")
    mount(parent)
    val el = tracker.createDiv(
      "el",
      onMountCallback(_ => assertEquals(root.unmount(), true)),
      tracker.createSpan("inner")
    )
    tracker.clear()

    parent.amend(el)
    tracker.assertEvents(
      _.mounted("el"),
      _.unmounted("parent"),
      _.mounted("inner"), // `el` is only unmounted when it's done mounting
      _.unmounted("el"),
      _.unmounted("inner")
    ).clear()
    assertEquals(ReactiveElement.isActive(parent), false)
    assertEquals(ReactiveElement.isActive(el), false)
    assertEquals(parent.ref.parentNode, null)
    assertUnhandledErrors()
  }
}
