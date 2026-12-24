package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.nodes.{DetachedRoot, ReactiveElement}
import com.raquo.laminar.utils.LifecycleSpec

/** When user code that runs on mount or unmount throws, the error is reported as
  * unhandled, and affects nothing else: the rest of the element, its descendants, its
  * siblings and its ancestors still mount and unmount as usual.
  */
class LifecycleErrorsSpec extends LifecycleSpec {

  // -- Unmount hook throws --

  Placements.all.foreach { placement =>

    it(s"element whose unmount hook throws is removed as usual – via ${placement.name}") {
      val f = new PlacementFixture(placement)(
        onUnmountCallback(_ => throw new Exception("unmount error"))
      )
      mount(f.root)
      f.tracker.assertEvents(
        _.mounted("before"),
        _.mounted("el"),
        _.mounted("inner"),
        _.mounted("after")
      ).clear()
      f.expectShown()

      withClue("remove el:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        assertUnhandledErrors("unmount error")
        f.expectHidden()
        f.assertReceivesEvents(isActive = false)
      }

      withClue("show el again:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.mounted("inner")
        )
        assertUnhandledErrors()
        f.expectShown()
        f.assertReceivesEvents(isActive = true)
      }

      withClue("remove el again:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        assertUnhandledErrors("unmount error")
        f.expectHidden()
        f.assertReceivesEvents(isActive = false)
      }
    }
  }

  // -- Mount hook throws --

  Placements.all.foreach { placement =>

    it(s"element whose mount hook throws is added as usual – via ${placement.name}") {
      val f = new PlacementFixture(placement, isShownInitially = false)(
        onMountCallback(_ => throw new Exception("mount error"))
      )
      mount(f.root)
      f.expectHidden()
      f.tracker.clear()
      assertUnhandledErrors()

      withClue("show el:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.mounted("inner")
        )
        assertUnhandledErrors("mount error")
        f.expectShown()
        f.assertReceivesEvents(isActive = true)
      }

      withClue("remove el:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.unmounted("inner")
        )
        assertUnhandledErrors()
        f.expectHidden()
        f.assertReceivesEvents(isActive = false)
      }

      withClue("show el again – the hook is called again:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.mounted("inner")
        )
        assertUnhandledErrors("mount error")
        f.expectShown()
        f.assertReceivesEvents(isActive = true)
      }
    }
  }

  // -- Several errors at once --

  it("the whole app mounts and unmounts, even if hooks at every level throw") {
    val tracker = createEventTracker()
    val shouldThrow = Var(true)

    def hooks(id: String): Modifier[HtmlElement] = List(
      onMountCallback[HtmlElement](_ => if (shouldThrow.now()) throw new Exception(s"mount error: $id")),
      onUnmountCallback[HtmlElement](_ => if (shouldThrow.now()) throw new Exception(s"unmount error: $id"))
    )

    val leaf = tracker.createSpan("leaf", hooks("leaf"))
    val item = tracker.createDiv(
      "item",
      hooks("item"),
      leaf
    )
    val list = tracker.createDiv(
      "list",
      hooks("list"),
      children <-- Val(List(item))
    )
    val sibling = tracker.createDiv("sibling", hooks("sibling"))
    val app = tracker.createDiv(
      "app",
      hooks("app"),
      list,
      sibling
    )
    tracker.clear()

    def assertAllMounted(): Unit = {
      tracker.assertEvents(
        _.mounted("app"),
        _.mounted("list"),
        _.mounted("item"),
        _.mounted("leaf"),
        _.mounted("sibling")
      ).clear()
      expectNode(
        div.of(
          "app",
          div.of("list", sentinel, div.of("item", span of "leaf"), sentinel),
          div of "sibling"
        )
      )
    }

    withClue("mount – every error is reported once:") {
      mount(app)
      assertAllMounted()
      assertUnhandledErrors(
        "mount error: app",
        "mount error: list",
        "mount error: item",
        "mount error: leaf",
        "mount error: sibling"
      )
    }

    withClue("unmount – every error is reported once:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("app"),
        _.unmounted("list"),
        _.unmounted("item"),
        _.unmounted("leaf"),
        _.unmounted("sibling")
      ).clear()
      assertUnhandledErrors(
        "unmount error: app",
        "unmount error: list",
        "unmount error: item",
        "unmount error: leaf",
        "unmount error: sibling"
      )
      assertEquals(containerNode.childNodes.length, 0)
      assertEquals(List(app, list, item, leaf, sibling).exists(ReactiveElement.isActive), false)
    }

    withClue("the same app can be mounted again:") {
      shouldThrow.set(false)
      mount(app)
      assertAllMounted()
      assertUnhandledErrors()
    }
  }

  it("child <-- finishes the swap if both the old and the new element's hooks throw") {
    val tracker = createEventTracker()
    val a = tracker.createDiv("a", onUnmountCallback(_ => throw new Exception("unmount error: a")))
    val b = tracker.createDiv("b", onMountCallback(_ => throw new Exception("mount error: b")))
    tracker.clear()
    val current = Var(a)
    mount(div(child <-- current))
    tracker.assertEvents(_.mounted("a")).clear()

    withClue("a -> b:") {
      current.set(b)
      tracker.assertEvents(
        _.unmounted("a"),
        _.mounted("b")
      ).clear()
      assertUnhandledErrors(
        "unmount error: a",
        "mount error: b"
      )
      expectNode(div.of(sentinel, div of "b"))
    }

    withClue("b -> a:") {
      current.set(a)
      tracker.assertEvents(
        _.unmounted("b"),
        _.mounted("a")
      ).clear()
      assertUnhandledErrors()
      expectNode(div.of(sentinel, div of "a"))
    }

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(_.unmounted("a")).clear()
      assertUnhandledErrors("unmount error: a")
    }
  }

  it("children <-- finishes the update if the hooks of several leaving and arriving items throw") {
    val tracker = createEventTracker()

    def item(id: String): Div = {
      tracker.createDiv(
        id,
        onMountCallback(_ => throw new Exception(s"mount error: $id")),
        onUnmountCallback(_ => throw new Exception(s"unmount error: $id"))
      )
    }

    val a = item("a")
    val b = item("b")
    val c = item("c")
    val d = item("d")
    val e = item("e")
    tracker.clear()
    val items = Var(List(a, b, c))

    withClue("[a, b, c]:") {
      mount(div(children <-- items))
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b"),
        _.mounted("c")
      ).clear()
      assertUnhandledErrors(
        "mount error: a",
        "mount error: b",
        "mount error: c"
      )
      expectNode(div.of(sentinel, div of "a", div of "b", div of "c", sentinel))
    }

    withClue("[d, b, e] – b stays mounted:") {
      items.set(List(d, b, e))
      tracker.assertEvents(
        _.mounted("d"),
        _.unmounted("a"),
        _.mounted("e"),
        _.unmounted("c")
      ).clear()
      assertUnhandledErrors(
        "mount error: d",
        "unmount error: a",
        "mount error: e",
        "unmount error: c"
      )
      expectNode(div.of(sentinel, div of "d", div of "b", div of "e", sentinel))
    }

    withClue("Nil:") {
      items.set(Nil)
      tracker.assertEvents(
        _.unmounted("d"), // in DOM order
        _.unmounted("b"),
        _.unmounted("e")
      ).clear()
      assertUnhandledErrors(
        "unmount error: d",
        "unmount error: b",
        "unmount error: e"
      )
      expectNode(div.of(sentinel, sentinel))
    }
  }

  // -- Other kinds of hooks --

  it("onMountUnmountCallbackWithState: the unmount hook is not called after the mount hook throws") {
    val tracker = createEventTracker()
    var shouldThrow = true
    val el = div(
      onMountUnmountCallbackWithState[Div, String](
        mount = _ => {
          tracker.logRaw("hook-mount")
          if (shouldThrow) {
            throw new Exception("mount error")
          }
          "state"
        },
        unmount = (_: Div, state: String) => {
          val _ = tracker.logRaw(s"hook-unmount:$state")
        }
      ),
      tracker.createSpan("inner")
    )
    tracker.clear()

    withClue("mount hook throws:") {
      mount(el)
      tracker.assertEvents(
        _.rawEvent("hook-mount"),
        _.mounted("inner")
      ).clear()
      assertUnhandledErrors("mount error")
    }

    withClue("there is nothing to undo on unmount:") {
      unmount()
      tracker.assertEvents(_.unmounted("inner")).clear()
      assertUnhandledErrors()
    }

    withClue("mount hook does not throw this time:") {
      shouldThrow = false
      mount(el)
      tracker.assertEvents(
        _.rawEvent("hook-mount"),
        _.mounted("inner")
      ).clear()
    }

    withClue("this time, there is something to undo on unmount:") {
      unmount()
      tracker.assertEvents(
        _.rawEvent("hook-unmount:state"),
        _.unmounted("inner")
      ).clear()
      assertUnhandledErrors()
    }
  }

  it("onMountBind callback that throws binds nothing on that mount") {
    val tracker = createEventTracker()
    val bus = new EventBus[Int]
    var shouldThrow = false
    val el = div(
      onMountBind { _ =>
        if (shouldThrow) {
          throw new Exception("mount error")
        }
        tracker.receive("bound", bus.events)
      },
      tracker.receive("other", bus.events)
    )

    withClue("callback does not throw:") {
      mount(el)
      bus.emit(1)
      tracker.assertEvents(
        _.received("bound", 1),
        _.received("other", 1)
      ).clear()
    }

    withClue("callback throws – the binding from the previous mount is not left over:") {
      unmount()
      shouldThrow = true
      mount(el)
      assertUnhandledErrors("mount error")
      bus.emit(2)
      tracker.assertEvents(_.received("other", 2)).clear()
    }

    withClue("callback does not throw again:") {
      unmount()
      shouldThrow = false
      mount(el)
      bus.emit(3)
      tracker.assertEvents(
        _.received("bound", 3),
        _.received("other", 3)
      ).clear()
      assertUnhandledErrors()
    }
  }

  // #TODO[Bug] This pins a known bug: on the third mount, we should not show content that
  //  belongs to the previous mount.
  it("onMountInsert callback that throws keeps the previous content, if any") {
    val tracker = createEventTracker()
    var shouldThrow = true
    var numMounts = 0
    val el = div(
      onMountInsert { _ =>
        numMounts += 1
        if (shouldThrow) {
          throw new Exception(s"mount error #$numMounts")
        }
        tracker.createSpan(s"content-$numMounts")
      },
      tracker.createSpan("static")
    )
    tracker.clear()

    withClue("first mount, callback throws – nothing to show:") {
      mount(el)
      tracker.assertEvents(_.mounted("static")).clear()
      assertUnhandledErrors("mount error #1")
      expectNode(div.of(sentinel, span of "static"))
    }

    withClue("second mount, callback does not throw:") {
      unmount()
      tracker.assertEvents(_.unmounted("static")).clear()
      shouldThrow = false
      mount(el)
      tracker.assertEvents(
        _.elementCreated("content-2"),
        _.mounted("content-2"),
        _.mounted("static")
      ).clear()
      assertUnhandledErrors()
      expectNode(div.of(sentinel, span of "content-2", span of "static"))
    }

    withClue("third mount, callback throws – it had no chance to replace the previous content:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("content-2"),
        _.unmounted("static")
      ).clear()
      shouldThrow = true
      mount(el)
      tracker.assertEvents(
        _.mounted("content-2"),
        _.mounted("static")
      ).clear()
      assertUnhandledErrors("mount error #3")
      expectNode(div.of(sentinel, span of "content-2", span of "static"))
    }

    withClue("fourth mount, callback does not throw:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("content-2"),
        _.unmounted("static")
      ).clear()
      shouldThrow = false
      mount(el)
      tracker.assertEvents(
        _.elementCreated("content-4"),
        _.mounted("content-4"),
        _.mounted("static")
      ).clear()
      assertUnhandledErrors()
      expectNode(div.of(sentinel, span of "content-4", span of "static"))
    }
  }

  it("adding a mount hook that throws to an already mounted element does not interrupt `amend`") {
    val tracker = createEventTracker()
    val el = tracker.createDiv("el")
    val inner = tracker.createSpan("inner")
    tracker.clear()
    mount(el)
    tracker.assertEvents(_.mounted("el")).clear()

    withClue("amend:") {
      el.amend(
        onMountCallback(_ => throw new Exception("mount error")),
        inner
      )
      tracker.assertEvents(_.mounted("inner")).clear()
      assertUnhandledErrors("mount error")
      expectNode(div.of("el", span of "inner"))
    }

    withClue("remount – the hook is still there:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("el"),
        _.unmounted("inner")
      ).clear()
      assertUnhandledErrors()
      mount(el)
      tracker.assertEvents(
        _.mounted("el"),
        _.mounted("inner")
      ).clear()
      assertUnhandledErrors("mount error")
    }
  }

  it("invalid `controlled` input is reported, and the rest of the page still mounts") {
    val tracker = createEventTracker()
    val app = div(
      input(
        typ := "checkbox",
        controlled(
          value <-- Val("a"), // should be `checked`
          onInput.mapToValue --> { _ => () }
        ),
        tracker.createSpan("inside")
      ),
      tracker.createSpan("sibling")
    )
    tracker.clear()

    withClue("mount:") {
      mount(app)
      tracker.assertEvents(
        _.mounted("inside"),
        _.mounted("sibling")
      ).clear()
      assertUnhandledErrors(
        """Can not add input controller (prop: `value` + event: `input`) to element `input [type=checkbox]`
          |- Cause: This element does not support `value` controlled property
          |- Suggestion: Use `checked` controlled property instead""".stripMargin
      )
    }

    withClue("unmount:") {
      unmount()
      tracker.assertEvents(
        _.unmounted("inside"),
        _.unmounted("sibling")
      ).clear()
      assertUnhandledErrors()
    }
  }

  // -- Other user code that runs on unmount --

  Placements.all.foreach { placement =>

    it(s"element is unmounted as usual if a custom stream that it's subscribed to throws when stopping – via ${placement.name}") {
      var emit: Int => Unit = _ => ()
      lazy val f: PlacementFixture = new PlacementFixture(placement)(
        EventStream.fromCustomSource[Int](
          start = (fireEvent, _, _, _) => {
            f.tracker.logRaw("stream-start")
            emit = fireEvent
          },
          stop = _ => {
            f.tracker.logRaw("stream-stop")
            throw new Exception("stop error")
          }
        ) --> { value =>
          val _ = f.tracker.logRaw(s"stream-value:$value")
        }
      )
      mount(f.root)
      f.tracker.clear()

      withClue("remove el:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.rawEvent("stream-stop"),
          _.unmounted("inner")
        )
        assertUnhandledErrors("stop error")
        f.expectHidden()
        f.assertReceivesEvents(isActive = false)
        emit(1)
        f.tracker.assertNoEvents
      }

      withClue("show el again – the stream starts again:") {
        f.isShown.set(true)
        f.assertMountEvents(
          _.mounted("el"),
          _.rawEvent("stream-start"),
          _.mounted("inner")
        )
        assertUnhandledErrors()
        f.expectShown()
        f.assertReceivesEvents(isActive = true)
        emit(2)
        f.tracker.assertEvents(_.rawEvent("stream-value:2")).clear()
      }

      withClue("remove el again:") {
        f.isShown.set(false)
        f.assertUnmountEvents(
          _.unmounted("el"),
          _.rawEvent("stream-stop"),
          _.unmounted("inner")
        )
        assertUnhandledErrors("stop error")
        f.expectHidden()
        f.assertReceivesEvents(isActive = false)
      }
    }
  }

  it("killing a subscription to a custom stream that throws when stopping") {
    val tracker = createEventTracker()
    val bus = new EventBus[Int]
    val source = EventStream.fromCustomSource[Int](
      start = (_, _, _, _) => (),
      stop = _ => {
        tracker.logRaw("stop")
        throw new Exception("stop error")
      }
    )
    val el = div(tracker.receive("before", bus.events))
    val sub = (source --> { _ => () }).bind(el)
    el.amend(tracker.receive("after", bus.events))
    mount(el)

    withClue("kill:") {
      sub.kill() // does not throw
      tracker.assertEvents(_.rawEvent("stop")).clear()
      assertUnhandledErrors("stop error")
      assertEquals(ReactiveElement.numDynamicSubscriptions(el, includeInserters = true), 2)
    }

    withClue("other subscriptions are not affected:") {
      bus.emit(1)
      tracker.assertEvents(
        _.received("before", 1),
        _.received("after", 1)
      ).clear()
    }

    withClue("unmount – the killed subscription is gone:") {
      unmount()
      bus.emit(2)
      tracker.assertNoEvents
      assertUnhandledErrors()
    }
  }

  // -- Elements that are not rendered by Laminar --

  it("DetachedRoot activates and deactivates completely if the element's hooks throw") {
    val tracker = createEventTracker()
    val el = tracker.createDiv(
      "el",
      onMountCallback(_ => throw new Exception("mount error")),
      onUnmountCallback(_ => throw new Exception("unmount error")),
      tracker.createSpan("inner")
    )
    tracker.clear()

    withClue("activate on creation:") {
      val root = new DetachedRoot(el, activateNow = true)
      tracker.assertEvents(
        _.mounted("el"),
        _.mounted("inner")
      ).clear()
      assertUnhandledErrors("mount error")
      assertEquals(root.isActive, true)

      root.deactivate()
      tracker.assertEvents(
        _.unmounted("el"),
        _.unmounted("inner")
      ).clear()
      assertUnhandledErrors("unmount error")
      assertEquals(root.isActive, false)

      root.activate()
      tracker.assertEvents(
        _.mounted("el"),
        _.mounted("inner")
      ).clear()
      assertUnhandledErrors("mount error")
      assertEquals(root.isActive, true)
    }
  }
}
