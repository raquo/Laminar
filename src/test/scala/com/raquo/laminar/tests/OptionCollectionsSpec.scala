package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.{Empty, Just, Maybe}
import com.raquo.laminar.utils.UnitSpec

import scala.scalajs.js

/** `Option`, `js.UndefOr` and custom `RenderableOpt` types: collections of 0 or 1 items
  * in static contexts, and the inputs of `child.maybe <--` / `text.maybe <--`, but not
  * of `children <--`. See notes/Implicits.md §4.
  */
class OptionCollectionsSpec extends UnitSpec {

  case class Comp(node: Span)

  implicit val compRenderable: RenderableNode[Comp] = RenderableNode(_.node)

  it("static: options of text, elements, and components") {
    val someText: Option[String] = Some("some")
    val noText: Option[String] = None
    val definedText: js.UndefOr[String] = "defined"
    val undefinedText: js.UndefOr[String] = js.undefined
    val definedEl: js.UndefOr[Span] = span("defined-el")
    val justEl: Maybe[Span] = Just(span("just-el"))
    val emptyEl: Maybe[Span] = Empty

    val el = div(
      someText,
      noText,
      None,
      Some(span("some-el")),
      Some(Comp(span("comp"))),
      definedText,
      undefinedText,
      definedEl,
      justEl,
      emptyEl,
      Just("just-text")
    )

    mount(el)

    expectNode(
      div.of(
        "some",
        span of "some-el",
        span of "comp",
        "defined",
        span of "defined-el",
        span of "just-el",
        "just-text"
      )
    )
  }

  it("setters: options of setters are Setter-s") {
    val optionSetter: Setter[Div] = Option(cls("option"))
    val undefOrSetter: Setter[Div] = js.defined(cls("undef-or"))
    val noneSetter: Setter[Div] = Option.empty[Setter[Div]]
    val asModifier: Modifier[Div] = Option(cls("as-modifier"))

    withClue("Runtime type where a Modifier is expected:") {
      assert(asModifier.isInstanceOf[Setter[?]], s"expected a Setter, got ${asModifier.getClass.getName}")
    }

    val el = div(
      optionSetter,
      undefOrSetter,
      noneSetter,
      asModifier
    )

    mount(el)

    expectNode(
      div.of(
        cls is "option undef-or as-modifier"
      )
    )
  }

  it("onMountInsert: options of components, and js.UndefOr-s") {
    val tracker = createEventTracker()
    val comp = Comp(tracker.createSpan("comp"))
    val undefOrComp: js.UndefOr[Comp] = Comp(tracker.createSpan("undef-or"))
    tracker.clear()

    mount(
      div(
        onMountInsert(_ => Some(comp)),
        onMountInsert(_ => undefOrComp),
        onMountInsert(_ => Option.empty[Comp])
      )
    )

    tracker.assertEvents(
      _.mounted("comp"),
      _.mounted("undef-or")
    ).clear()

    expectNode(
      div.of(
        sentinel,
        span of "comp",
        sentinel,
        sentinel,
        span of "undef-or",
        sentinel,
        sentinel, // empty Option
        sentinel
      )
    )
  }

  it("child.maybe <--: Option, js.UndefOr, and custom RenderableOpt types") {
    val tracker = createEventTracker()
    val bus = new EventBus[Int]

    val el = div(
      child.maybe <-- bus.events.map { i =>
        if (i > 0) {
          Some(tracker.createSpan(s"option-$i"))
        } else {
          None
        }
      },
      child.maybe <-- bus.events.map { i =>
        if (i > 0) {
          js.defined(Comp(tracker.createSpan(s"undef-or-$i")))
        } else {
          js.undefined
        }
      },
      child.maybe <-- bus.events.map { i =>
        if (i > 0) {
          Just(Comp(tracker.createSpan(s"just-$i")))
        } else {
          Empty
        }
      }
    )

    mount(el)

    withClue("Initial, empty:") {
      tracker.assertNoEvents

      expectNode(
        div.of(
          sentinel,
          sentinel,
          sentinel
        )
      )
    }

    withClue("Emit 1:") {
      bus.emit(1)

      tracker.assertEvents(
        _.elementCreated("option-1"),
        _.mounted("option-1"),
        _.elementCreated("undef-or-1"),
        _.mounted("undef-or-1"),
        _.elementCreated("just-1"),
        _.mounted("just-1")
      ).clear()

      expectNode(
        div.of(
          sentinel,
          span of "option-1",
          sentinel,
          span of "undef-or-1",
          sentinel,
          span of "just-1"
        )
      )
    }

    withClue("Emit 0:") {
      bus.emit(0)

      tracker.assertEvents(
        _.unmounted("option-1"),
        _.unmounted("undef-or-1"),
        _.unmounted("just-1")
      ).clear()

      expectNode(
        div.of(
          sentinel,
          sentinel, // empty
          sentinel,
          sentinel, // empty
          sentinel,
          sentinel // empty
        )
      )
    }

    withClue("Emit 2:") {
      bus.emit(2)

      tracker.assertEvents(
        _.elementCreated("option-2"),
        _.mounted("option-2"),
        _.elementCreated("undef-or-2"),
        _.mounted("undef-or-2"),
        _.elementCreated("just-2"),
        _.mounted("just-2")
      ).clear()

      expectNode(
        div.of(
          sentinel,
          span of "option-2",
          sentinel,
          span of "undef-or-2",
          sentinel,
          span of "just-2"
        )
      )
    }
  }

  it("child.maybe <--: typed sources, and different optional types in one source") {
    val bus = new EventBus[Int]

    val undefOrs: EventStream[js.UndefOr[Comp]] = bus.events.map { i =>
      if (i > 0) {
        js.defined(Comp(span(s"typed-undef-or-$i")))
      } else {
        js.undefined
      }
    }
    val maybes: EventStream[Maybe[Comp]] = bus.events.map { i =>
      if (i > 0) {
        Just(Comp(span(s"typed-just-$i")))
      } else {
        Empty
      }
    }

    val el = div(
      child.maybe <-- undefOrs,
      child.maybe <-- maybes,
      child.maybe <-- bus.events.map {
        case 1 => Some("mixed-text")
        case 2 => js.defined(div("mixed-div"))
        case 3 => Just(Comp(span("mixed-comp")))
        case _ => Empty
      }
    )

    mount(el)

    withClue("Emit 1:") {
      bus.emit(1)

      expectNode(
        div.of(
          sentinel,
          span of "typed-undef-or-1",
          sentinel,
          span of "typed-just-1",
          sentinel,
          "mixed-text"
        )
      )
    }

    withClue("Emit 2:") {
      bus.emit(2)

      expectNode(
        div.of(
          sentinel,
          span of "typed-undef-or-2",
          sentinel,
          span of "typed-just-2",
          sentinel,
          div of "mixed-div"
        )
      )
    }

    withClue("Emit 3:") {
      bus.emit(3)

      expectNode(
        div.of(
          sentinel,
          span of "typed-undef-or-3",
          sentinel,
          span of "typed-just-3",
          sentinel,
          span of "mixed-comp"
        )
      )
    }

    withClue("Emit 0:") {
      bus.emit(0)

      expectNode(
        div.of(
          sentinel,
          sentinel, // js.undefined
          sentinel,
          sentinel, // Empty
          sentinel,
          sentinel // Empty
        )
      )
    }
  }

  it("text.maybe <--: Option, js.UndefOr, and custom RenderableOpt types") {
    val bus = new EventBus[Int]

    val el = div(
      text.maybe <-- bus.events.map { i =>
        if (i > 0) {
          Some(s"option-$i")
        } else {
          None
        }
      },
      // Inferred as `Unit | Int` on Scala 3
      text.maybe <-- bus.events.map { i =>
        if (i > 0) {
          js.defined(i)
        } else {
          js.undefined
        }
      },
      text.maybe <-- bus.events.map { i =>
        if (i > 0) {
          Just(s"just-$i")
        } else {
          Empty
        }
      }
    )

    mount(el)

    withClue("Emit 1:") {
      bus.emit(1)

      expectNode(
        div.of(
          sentinel,
          "option-1",
          sentinel,
          "1",
          sentinel,
          "just-1"
        )
      )
    }

    withClue("Emit 0:") {
      bus.emit(0)

      expectNode(
        div.of(
          sentinel,
          sentinel,
          sentinel
        )
      )
    }

    withClue("Emit 2:") {
      bus.emit(2)

      expectNode(
        div.of(
          sentinel,
          "option-2",
          sentinel,
          "2",
          sentinel,
          "just-2"
        )
      )
    }
  }

  it("text.maybe <--: TextNode-s are inserted as is") {
    val optionNode = new TextNode("option")
    val undefOrNode = new TextNode("undef-or")

    val el = div(
      text.maybe <-- Val(Some(optionNode)),
      text.maybe <-- Val(js.defined(undefOrNode))
    )

    mount(el)

    expectNode(
      div.of(
        sentinel,
        "option",
        sentinel,
        "undef-or"
      )
    )

    withClue("The provided TextNode-s themselves are in the DOM, not copies:") {
      assert(optionNode.ref.parentNode == el.ref, "optionNode is not in el")
      assert(undefOrNode.ref.parentNode == el.ref, "undefOrNode is not in el")
    }
  }

  it("child.maybe <--: TextNode-s are inserted as is") {
    val optionNode = new TextNode("option")
    val undefOrNode = new TextNode("undef-or")
    val justNode = new TextNode("just")
    val typedUndefOrNode = new TextNode("typed-undef-or")

    val typedUndefOrs: EventStream[js.UndefOr[TextNode]] = EventStream.fromValue(js.defined(typedUndefOrNode))

    val el = div(
      child.maybe <-- EventStream.fromValue(Some(optionNode)),
      child.maybe <-- EventStream.fromValue(js.defined(undefOrNode)),
      child.maybe <-- EventStream.fromValue(Just(justNode)),
      child.maybe <-- typedUndefOrs
    )

    mount(el)

    expectNode(
      div.of(
        sentinel,
        "option",
        sentinel,
        "undef-or",
        sentinel,
        "just",
        sentinel,
        "typed-undef-or"
      )
    )

    withClue("The provided TextNode-s themselves are in the DOM, not copies:") {
      assert(optionNode.ref.parentNode == el.ref, "optionNode is not in el")
      assert(undefOrNode.ref.parentNode == el.ref, "undefOrNode is not in el")
      assert(justNode.ref.parentNode == el.ref, "justNode is not in el")
      assert(typedUndefOrNode.ref.parentNode == el.ref, "typedUndefOrNode is not in el")
    }
  }

  it("REFERENCE: child <-- re-emitting the same element does not re-mount it") {
    val tracker = createEventTracker()
    val bus = new EventBus[Int]
    val span1 = tracker.createSpan("span")
    tracker.clear()

    val el = div(
      child <-- bus.events.mapTo(span1)
    )

    mount(el)

    withClue("Emit 1:") {
      bus.emit(1)

      tracker.assertEvents(
        _.mounted("span")
      ).clear()
    }

    withClue("Emit 1 again:") {
      bus.emit(1)

      tracker.assertNoEvents

      expectNode(
        div.of(
          sentinel,
          span of "span"
        )
      )
    }
  }

  it("child.maybe <--: re-emitting the same element does not re-mount it, for every optional type") {
    val tracker = createEventTracker()
    val bus = new EventBus[Int]
    val optionSpan = tracker.createSpan("option")
    val undefOrSpan = tracker.createSpan("undef-or")
    val justSpan = tracker.createSpan("just")
    val typedUndefOrSpan = tracker.createSpan("typed-undef-or")
    tracker.clear()

    // Typed, so it goes through the generic extension method, not the member method
    val typedUndefOrs: EventStream[js.UndefOr[Span]] = bus.events.map { i =>
      if (i > 0) {
        js.defined(typedUndefOrSpan)
      } else {
        js.undefined
      }
    }

    val el = div(
      child.maybe <-- bus.events.map { i =>
        if (i > 0) {
          Some(optionSpan)
        } else {
          None
        }
      },
      child.maybe <-- bus.events.map { i =>
        if (i > 0) {
          js.defined(undefOrSpan)
        } else {
          js.undefined
        }
      },
      child.maybe <-- bus.events.map { i =>
        if (i > 0) {
          Just(justSpan)
        } else {
          Empty
        }
      },
      child.maybe <-- typedUndefOrs
    )

    mount(el)

    withClue("Emit 1:") {
      bus.emit(1)

      tracker.assertEvents(
        _.mounted("option"),
        _.mounted("undef-or"),
        _.mounted("just"),
        _.mounted("typed-undef-or")
      ).clear()
    }

    withClue("Emit 1 again:") {
      bus.emit(1)

      tracker.assertNoEvents

      expectNode(
        div.of(
          sentinel,
          span of "option",
          sentinel,
          span of "undef-or",
          sentinel,
          span of "just",
          sentinel,
          span of "typed-undef-or"
        )
      )
    }

    withClue("Emit 0:") {
      bus.emit(0)

      tracker.assertEvents(
        _.unmounted("option"),
        _.unmounted("undef-or"),
        _.unmounted("just"),
        _.unmounted("typed-undef-or")
      ).clear()

      expectNode(
        div.of(
          sentinel,
          sentinel, // None
          sentinel,
          sentinel, // js.undefined
          sentinel,
          sentinel, // Empty
          sentinel,
          sentinel // js.undefined
        )
      )
    }
  }

  it("child.maybe <-- and text.maybe <-- do not accept non-optional values") {
    // #Note: Plain nodes like `Val(span())` compile on Scala 3, where a node is also
    //  a `js.UndefOr` of itself.
    assertTypeError("div(child.maybe <-- Val(List(span())))")
    assertTypeError("div(text.maybe <-- Val(\"text\"))")
    assertTypeError("div(text.maybe <-- Val(Option(span())))")
  }

  it("children <-- does not accept Option, js.UndefOr, or custom RenderableOpt types") {
    assertTypeError("div(children <-- Val(Option(span())))")
    assertTypeError("div(children <-- Val(js.defined(span())))")
    assertTypeError("div(children <-- Val(Option(Comp(span()))))")
    assertTypeError("div(children <-- Val(Just(span())))")
  }
}
