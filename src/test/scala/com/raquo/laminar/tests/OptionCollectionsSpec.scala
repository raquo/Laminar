package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.utils.UnitSpec

import scala.scalajs.js

/** `Option` and `js.UndefOr` are collections of 0 or 1 items in static contexts, but
  * not in `children <--`, where `child.maybe <--` is the way. See notes/Implicits.md §4.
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

  it("children <-- does not accept Option or js.UndefOr") {
    assertTypeError("div(children <-- Val(Option(span())))")
    assertTypeError("div(children <-- Val(js.defined(span())))")
    assertTypeError("div(children <-- Val(Option(Comp(span()))))")
  }
}
