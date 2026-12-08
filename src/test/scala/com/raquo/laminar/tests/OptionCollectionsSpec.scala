package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.utils.UnitSpec

import scala.scalajs.js

/** `Option` and `js.UndefOr` have `RenderableSeq` instances, so Laminar treats them as
  * collections of 0 or 1 items wherever it accepts a collection. See notes/Implicits.md.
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

    val el = div(
      someText,
      noText,
      None,
      Some(span("some-el")),
      Some(Comp(span("comp"))),
      definedText,
      undefinedText,
      definedEl
    )

    mount(el)

    expectNode(
      div.of(
        "some",
        span of "some-el",
        span of "comp",
        "defined",
        span of "defined-el"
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

  it("children <-- options of components, and js.UndefOr-s") {
    val tracker = createEventTracker()
    val compBus = new EventBus[Option[Comp]]
    val undefOrBus = new EventBus[js.UndefOr[Span]]

    mount(
      div(
        children <-- compBus.events,
        children <-- undefOrBus.events
      )
    )

    withClue("Defined: both items mount:") {
      val comp = Comp(tracker.createSpan("comp"))
      val undefOrSpan = tracker.createSpan("undef-or")
      tracker.clear()
      compBus.emit(Some(comp))
      undefOrBus.emit(undefOrSpan)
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
          sentinel
        )
      )
    }

    withClue("Empty: both items unmount, only sentinels remain:") {
      compBus.emit(None)
      undefOrBus.emit(js.undefined)
      tracker.assertEvents(
        _.unmounted("comp"),
        _.unmounted("undef-or")
      ).clear()
      expectNode(
        div.of(
          sentinel,
          sentinel,
          sentinel,
          sentinel
        )
      )
    }
  }
}
