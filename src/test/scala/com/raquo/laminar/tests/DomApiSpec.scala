package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.api.L.{mathml => m}
import com.raquo.laminar.api.L.{svg => s}
import com.raquo.laminar.domapi.{DomApi, DomError}
import com.raquo.laminar.fixtures.{DoubleRangeElement, IntRangeElement}
import com.raquo.laminar.utils.UnitSpec
import org.scalajs.dom

import scala.scalajs.js

class DomApiSpec extends UnitSpec {

  color.rgb(200, 100, 0, 0.5).value == "rgb(200 100 0 / 0.5)"

  it("HTML: parses") {
    expectNode(
      DomApi.unsafeParseHtmlString("<div class='foo bar'>Hello <b>world</b></div>"),
      div of (
        className is "foo bar",
        "Hello ",
        b of "world"
      )
    )
  }

  it("HTML: parses with extra newlines and spaces") {
    expectNode(
      DomApi.unsafeParseHtmlString(" \n <div class='foo bar'>Hello <b>world</b></div> \n "),
      div of (
        className is "foo bar",
        "Hello ",
        b of "world"
      )
    )
  }

  it("HTML: parses [div]") {
    expectNode(
      DomApi.unsafeParseHtmlString("<div class='foo bar'>Hello <b>world</b></div>", div),
      div of (
        className is "foo bar",
        "Hello ",
        b of "world"
      )
    )
  }

  it("HTML: fails on multiple elements") {
    val caught = intercept[Exception] {
      DomApi.unsafeParseHtmlString("<div class='foo bar'>Hello <b>world</b></div><span></span", div)
    }
    assert(caught.getMessage == "Error parsing HTML string: expected exactly 1 element, got 2")
  }

  it("HTML: fails on incorrect tag name when expected tag is provided") {
    val caught = intercept[Exception] {
      DomApi.unsafeParseHtmlString("<div class='foo bar'>Hello <b>world</b></div>", span)
    }
    assert(caught.getMessage == "Error parsing HTML string: expected HTML <span>, got different tag name: `HTML <DIV>`")
  }

  it("SVG: parses SVG tag") {
    expectNode(
      DomApi.unsafeParseSvgString("<svg height=\"200\" width='400'><circle cx='200' cy='15' r='30' fill='red'></circle></svg>"),
      s.svg of (
        s.height is "200",
        s.width is "400",
        s.circle of (
          s.cx is "200",
          s.cy is "15",
          s.r is "30",
          s.fill is "red"
        )
      )
    )
  }

  it("SVG: parses SVG tag with extra newlines and spaces") {
    expectNode(
      DomApi.unsafeParseSvgString(" \n <svg height=\"200\" width='400'><circle cx='200' cy='15' r='30' fill='red'></circle></svg> \n "),
      s.svg of (
        s.height is "200",
        s.width is "400",
        s.circle of (
          s.cx is "200",
          s.cy is "15",
          s.r is "30",
          s.fill is "red"
        )
      )
    )
  }

  it("SVG: parses CIRCLE tag") {
    expectNode(
      DomApi.unsafeParseSvgString("<circle cx='200' cy='15' r='30' fill='red'></circle>", s.circle),
      s.circle of (
        s.cx is "200",
        s.cy is "15",
        s.r is "30",
        s.fill is "red"
      )
    )
    expectNode(
      DomApi.unsafeParseSvgString("<circle cx='200' cy='15' r='30' fill='red'></circle>"),
      s.circle of (
        s.cx is "200",
        s.cy is "15",
        s.r is "30",
        s.fill is "red"
      )
    )
  }

  it("SVG: fails on multiple elements") {
    val caught1 = intercept[Exception] {
      DomApi.unsafeParseSvgString("<svg height=\"200\" width='400'></svg><circle cx='200' cy='15' r='30' fill='red'></circle>", s.svg)
    }
    assert(caught1.getMessage == "Error parsing SVG string: expected exactly 1 element, got 2")
    val caught2 = intercept[Exception] {
      DomApi.unsafeParseSvgString("<svg height=\"200\" width='400'></svg><circle cx='200' cy='15' r='30' fill='red'></circle>")
    }
    assert(caught2.getMessage == "Error parsing SVG string: expected exactly 1 element, got 2")
  }

  it("SVG: fails on incorrect tag name when expected tag is provided") {
    val caught = intercept[Exception] {
      DomApi.unsafeParseSvgString("<circle cx='200' cy='15' r='30' fill='red'></circle>", s.svg)
    }
    assert(caught.getMessage == "Error parsing SVG string: expected SVG <svg>, got different tag name: `SVG <circle>`")
  }

  // #Note JSDOM does not really support MathML, but it does parse elements into
  //  the MathML namespace, which is enough to exercise these methods.
  //  https://github.com/jsdom/jsdom/issues/3515

  it("MathML: parses MATH tag") {
    expectNode(
      DomApi.unsafeParseMathMlString("<math display='block'><mrow><mi>x</mi><mo>=</mo><mn>2</mn></mrow></math>"),
      m.mathTag of (
        m.display is "block",
        m.mrow of (
          m.mi of "x",
          m.mo of "=",
          m.mn of "2"
        )
      )
    )
  }

  it("MathML: parses MATH tag with extra newlines and spaces") {
    expectNode(
      DomApi.unsafeParseMathMlString(" \n <math display='block'><mrow><mi>x</mi><mo>=</mo><mn>2</mn></mrow></math> \n "),
      m.mathTag of (
        m.display is "block",
        m.mrow of (
          m.mi of "x",
          m.mo of "=",
          m.mn of "2"
        )
      )
    )
  }

  it("MathML: parses MROW tag") {
    expectNode(
      DomApi.unsafeParseMathMlString("<mrow><mi>a</mi><mo>+</mo><mi>b</mi></mrow>", m.mrow),
      m.mrow of (
        m.mi of "a",
        m.mo of "+",
        m.mi of "b"
      )
    )
    expectNode(
      DomApi.unsafeParseMathMlString("<mrow><mi>a</mi><mo>+</mo><mi>b</mi></mrow>"),
      m.mrow of (
        m.mi of "a",
        m.mo of "+",
        m.mi of "b"
      )
    )
  }

  it("MathML: fails on multiple elements") {
    val caught1 = intercept[Exception] {
      DomApi.unsafeParseMathMlString("<mrow><mi>a</mi></mrow><mi>b</mi>", m.mrow)
    }
    assert(caught1.getMessage == "Error parsing MathML string: expected exactly 1 element, got 2")
    val caught2 = intercept[Exception] {
      DomApi.unsafeParseMathMlString("<mrow><mi>a</mi></mrow><mi>b</mi>")
    }
    assert(caught2.getMessage == "Error parsing MathML string: expected exactly 1 element, got 2")
  }

  it("MathML: fails on incorrect tag name when expected tag is provided") {
    val caught = intercept[Exception] {
      DomApi.unsafeParseMathMlString("<mi>x</mi>", m.mrow)
    }
    assert(caught.getMessage == "Error parsing MathML string: expected MathML <mrow>, got different tag name: `MathML <mi>`")
  }

  it("jsTagName: matches case for both HTML, SVG, and MathML elements") {
    a.jsTagName == a().ref.tagName
    div.jsTagName == div().ref.tagName
    svg.svg.jsTagName == svg.svg().ref.tagName
    svg.circle.jsTagName == svg.circle().ref.tagName
    mathml.mathTag.jsTagName == mathml.mathTag().ref.tagName
    mathml.annotation.jsTagName == mathml.annotation().ref.tagName
  }

  // https://github.com/raquo/Laminar/issues/196
  it("insertChildAfter: does not update maybeParent when insertion fails") {
    withCollectedAirstreamErrors { errors =>
      val noSlot: js.UndefOr[String] = js.undefined

      val childInParent = span("in parent")
      val parent = div(childInParent)

      // referenceChild lives in a separate container, so referenceChild.nextSibling
      // is referenceChildSibling, which is NOT a child of parent. The resulting
      // parent.insertBefore(newChild, referenceChildSibling) throws NotFoundError.
      val referenceChildSibling = span("sibling")
      val referenceChild = span("reference")
      val _otherContainer = div(referenceChild, referenceChildSibling)

      val newChild = span("new")

      mount(parent)

      assertEquals(newChild.maybeParent, None)

      val inserted = DomApi.insertChildAfter(
        parent = parent,
        owner = parent,
        newChild = newChild,
        referenceChildRef = referenceChild.ref,
        slotName = noSlot
      )

      assert(!inserted)
      // Before the fix, setParent was called unconditionally, so newChild.maybeParent
      // would be incorrectly set to Some(parent) despite the insertion never happening.
      assertEquals(newChild.maybeParent, None)
      expectNode(div.of(span of "in parent"))

      assertEquals(errors.size, 1)
      assert(errors.head.isInstanceOf[DomError])
    }
  }

  it("insertChildAfter: fails when the reference node is the last child of another parent") {
    withCollectedAirstreamErrors { errors =>
      val noSlot: js.UndefOr[String] = js.undefined

      val parent = div(span("in parent"))

      // referenceChild has no next sibling, but it's not a child of parent,
      // so this must fail like it does above, instead of appending to parent.
      val referenceChild = span("reference")
      val _otherContainer = div(referenceChild)

      val newChild = span("new")

      mount(parent)

      val inserted = DomApi.insertChildAfter(
        parent = parent,
        owner = parent,
        newChild = newChild,
        referenceChildRef = referenceChild.ref,
        slotName = noSlot
      )

      assert(!inserted)
      assertEquals(newChild.maybeParent, None)
      expectNode(div.of(span of "in parent"))

      assertEquals(errors.size, 1)
      assert(errors.head.getMessage.contains("NotFoundError"), errors.head.getMessage)
    }
  }

  describe("deletes html props") {

    it("indeterminate") {
      val el = input(
        typ("checkbox"),
        indeterminate(true)
      )

      mount(el)

      expectNode(input of (
        typ is "checkbox",
        indeterminate is true
      ))

      DomApi.setHtmlProperty(el, indeterminate, null)

      expectNode(input of (
        typ is "checkbox",
        indeterminate is false
      ))
    }

    it("checked & defaultChecked") {
      val el = input(
        typ("checkbox"),
        defaultChecked(true),
        checked(true)
      )

      mount(el)

      expectNode(input of (
        typ is "checkbox",
        defaultChecked is true,
        checked is true
      ))

      DomApi.setHtmlProperty(el, checked, null)

      expectNode(input of (
        typ is "checkbox",
        defaultChecked is true,
        checked is false
      ))

      DomApi.setHtmlProperty(el, defaultChecked, null)

      expectNode(input of (
        typ is "checkbox",
        defaultChecked is false,
        checked is false
      ))

      assertEquals(el.ref.hasAttribute("checked"), false)
    }

    it("value") {

      val el = input(
        typ("input"),
        defaultValue("default"),
        value("hello")
      )

      mount(el)

      expectNode(input of (
        typ is "input",
        defaultValue is "default",
        value is "hello"
      ))

      DomApi.setHtmlProperty(el, value, null)

      expectNode(input of (
        typ is "input",
        defaultValue is "default",
        value.isEmpty
      ))

      assertEquals(el.ref.value, "") // just to be sure that we'll read the default empty strnig value
    }

    it("select.value & option.selected") {

      val options = List(
        option(value("v1"), "V1"),
        option(value("v2"), "V2"),
        option(value("v3"), "V3")
      )

      val el = select(
        options,
        value("v2")
      )

      mount(el)

      expectNode(select of (
        option of (value is "v1", selected is false, "V1"),
        option of (value is "v2", selected is true, "V2"),
        option of (value is "v3", selected is false, "V3")
      ))

      DomApi.setHtmlProperty(el, value, null)

      expectNode(select of (
        option of (value is "v1", selected is false, "V1"),
        option of (value is "v2", selected is false, "V2"),
        option of (value is "v3", selected is false, "V3")
      ))

      DomApi.setHtmlProperty(options(2), selected, true)

      expectNode(select of (
        option of (value is "v1", selected is false, "V1"),
        option of (value is "v2", selected is false, "V2"),
        option of (value is "v3", selected is true, "V3")
      ))

      // #TODO[Test] The below appears to work in a real browser, but JSDOM does not simulate it correctly

      // DomApi.unsetHtmlProperty(options(2), selected)
      //
      // expectNode(select of(
      //   option of (value is "v1", selected is false, "V1"),
      //   option of (value is "v2", selected is false, "V2"),
      //   option of (value is "v3", selected is false, "V3")
      // ))
    }
  }

  describe("debugNodeDescription") {

    it("HTML element with an id") {
      val el = div(idAttr("main")).ref
      assertEquals(DomApi.debugNodeDescription(el), "div#main")
    }

    it("HTML element with classes (no id)") {
      val el = span(cls("foo", "bar")).ref
      assertEquals(DomApi.debugNodeDescription(el), "span.foo.bar")
    }

    it("HTML element with neither id nor class") {
      val el = div().ref
      assertEquals(DomApi.debugNodeDescription(el), "div")
    }

    it("text node") {
      val node = dom.document.createTextNode("hello")
      assertEquals(DomApi.debugNodeDescription(node), "#text hello")
    }

    it("text node truncates content longer than 30 chars") {
      val node = dom.document.createTextNode("a" * 40)
      assertEquals(DomApi.debugNodeDescription(node), "#text " + ("a" * 30) + "...")
    }

    it("comment node") {
      val node = dom.document.createComment("hi")
      assertEquals(DomApi.debugNodeDescription(node), "#comment hi")
    }
  }

  it("DomApi.getValue returns string from numeric values") {
    val intEl = IntRangeElement.of(
      _.value := 10 // Int
    )
    assertEquals(DomApi.getValue(intEl.ref), "10")

    val doubleEl = DoubleRangeElement.of(
      _.value := 11.0 // whole Double
    )

    // --

    doubleEl.amend(
      DoubleRangeElement.value := 12.5 // fractional Double
    )
    assertEquals(DomApi.getValue(doubleEl.ref), "12.5")
  }
}
