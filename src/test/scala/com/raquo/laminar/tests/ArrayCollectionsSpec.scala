package com.raquo.laminar.tests

import com.raquo.ew
import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.ButtonElement
import com.raquo.laminar.nodes.ReactiveElement
import com.raquo.laminar.utils.UnitSpec

import scala.scalajs.js

/** `scala.Array` (e.g. Scala 3 enum `.values`), `js.Array`, `ew.JsArray` and `ew.JsVector`
  * are invariant and not `Seq`-s. These tests check that they work in every Laminar context
  * that accepts a `Seq`. Invariance matters for collections of setters, whose inferred element
  * type is usually a Setter subtype. See also `ApiImportCollectionsSpec`.
  */
class ArrayCollectionsSpec extends UnitSpec {

  case class Color(label: String)

  val colors: Array[Color] = Array(Color("red"), Color("green"), Color("blue"))

  // Lets `Color` itself be rendered, like a component.
  implicit val colorRenderable: RenderableNode[Color] = RenderableNode((c: Color) => span(c.label))

  it("static: arrays of elements, text, and components") {
    val el = div(
      colors.map(c => span(c.label)),
      colors.map(_.label),
      colors
    )

    mount(el)

    expectNode(
      div.of(
        span of "red",
        span of "green",
        span of "blue",
        "red",
        "green",
        "blue",
        span of "red",
        span of "green",
        span of "blue"
      )
    )

    // One pilot sub per span. Dynamic inserters would add sentinels and their subscriptions.
    assertEquals(ReactiveElement.numDynamicSubscriptions(el, includeInserters = true), 6)
  }

  it("inline Array(...) literals, and mixed setter types, where a Modifier is expected") {
    // In Scala 2, inline `Array(...)` literals depend on `seqToSetter`, see its comment.
    // Mixed setter types infer an element type of exactly `Setter[_]`.
    val el = div(
      Array("a", "b"),
      Array(span("x")),
      Array(cls("array")),
      Array(cls("mixed-array"), title("t")),
      List(cls("mixed-list"), idAttr("i")),
      Array(cls("with-binder"), onClick --> (_ => ())),
      Array(Array(cls("nested-array"))),
      Array(Array("nested-a")),
      List(Array("nested-b"), Array("nested-c"))
    )

    mount(el)

    expectNode(
      div.of(
        cls is "array mixed-array mixed-list with-binder nested-array",
        title is "t",
        idAttr is "i",
        "a",
        "b",
        span of "x",
        "nested-a",
        "nested-b",
        "nested-c"
      )
    )
  }

  it("setters: as a modifier, as a Setter, and in onMountSet") {
    // `Array` is invariant, so its inferred element type is a Setter subtype
    // (`CompositeKeySetter[_, ReactiveElement.Base]`), not exactly `Setter[Div]`.
    val asSetter: Setter[Div] = colors.map(c => cls(c.label + "-setter"))

    val el = div(
      // Guards implicit priority: ambiguous if `seqToSetter` is as specific as `seqToModifier`
      colors.map(c => cls(c.label)),
      asSetter,
      onMountSet(_ => colors.map(c => cls(c.label + "-mount")))
    )

    mount(el)

    expectNode(
      div.of(
        cls is "red green blue red-setter green-setter blue-setter red-mount green-mount blue-mount"
      )
    )
  }

  it("setters: collections of setters combine into a Setter, even where a Modifier is expected") {
    def assertSetter(clue: String, mod: Modifier[Div]): Unit = {
      withClue(clue + ":") {
        assert(mod.isInstanceOf[Setter[_]], s"expected a Setter, got ${mod.getClass.getName}")
      }
    }

    assertSetter("Array of one setter type", colors.map(c => cls(c.label)))
    assertSetter("Inline Array of one setter type", Array(cls("a")))
    assertSetter("Inline Array of mixed setter types", Array(cls("a"), title("t")))
    assertSetter("List of one setter type", List(cls("a")))
    assertSetter("List of mixed setter types", List(cls("a"), title("t")))
    assertSetter("js.Array", js.Array(cls("a")))

    // -- Collections of non-setters stay plain modifiers

    def assertNotSetter(clue: String, mod: Modifier[Div]): Unit = {
      withClue(clue + ":") {
        assert(!mod.isInstanceOf[Setter[_]], s"expected a non-Setter, got ${mod.getClass.getName}")
      }
    }

    assertNotSetter("Array of strings", Array("a"))
    assertNotSetter("Array of elements", Array(span("a")))
    assertNotSetter("Array of binders", Array(onClick --> (_ => ())))
    assertNotSetter("Array of setters and binders", Array(cls("a"), onClick --> (_ => ())))
  }

  it("setters: mixed setter types, other invariant collections, nested collections, SVG") {
    val mixedSetter: Setter[Div] = Array(cls("mixed"), title("t"), height.px(10))
    val jsArraySetter: Setter[Div] = js.Array(cls("js-array"))
    val ewJsArraySetter: Setter[Div] = ew.JsArray(cls("ew-js-array"))
    val ewJsVectorSetter: Setter[Div] = ew.JsVector(cls("ew-js-vector"))
    // Nested collections of setters only work where a Modifier is expected
    val nestedModifier: Modifier[Div] = List(
      colors.map(c => cls(c.label)),
      Array(cls("nested"))
    )

    val el = div(
      mixedSetter,
      jsArraySetter,
      ewJsArraySetter,
      ewJsVectorSetter,
      nestedModifier
    )

    mount(el)

    expectNode(
      div.of(
        cls is "mixed js-array ew-js-array ew-js-vector red green blue nested",
        title is "t",
        height is "10px"
      )
    )

    // --

    val svgSetter: Setter[SvgElement] = colors.map(c => svg.cls(c.label))

    val svgEl = svg.svg(svgSetter)

    svgEl.ref.getAttribute("class") shouldBe "red green blue"
  }

  it("composite keys don't accept arrays, but spliced arrays work") {
    // Composite keys only have value mappers for `Seq`-s, see notes/Implicits.md
    assertTypeError("""cls(Array("a"))""")

    val classes = Array("a", "b")
    val el = div(
      cls(classes: _*)
    )

    mount(el)

    expectNode(
      div.of(
        cls is "a b"
      )
    )
  }

  it("binders: an array of event listeners") {
    val tracker = createEventTracker()

    val el = div(
      colors.map(c => onClick --> (_ => tracker.logRaw(s"click:${c.label}")))
    )

    mount(el)

    el.ref.click()

    tracker.assertEvents(
      _.rawEvent("click:red"),
      _.rawEvent("click:green"),
      _.rawEvent("click:blue")
    ).clear()
  }

  it("children <-- arrays of components and of elements") {
    val tracker = createEventTracker()
    val colorBus = new EventBus[Array[Color]]

    val colorSpans = colors.map(c => c -> tracker.createSpan(c.label)).toMap
    tracker.clear()

    mount(div(
      children <-- colorBus.events,
      children <-- colorBus.events.map(_.map(colorSpans))
    ))

    withClue("Emit all colors:") {
      colorBus.emit(colors)
      tracker.assertEvents(
        _.mounted("red"),
        _.mounted("green"),
        _.mounted("blue")
      ).clear()
      expectNode(
        div.of(
          sentinel,
          span of "red",
          span of "green",
          span of "blue",
          sentinel,
          sentinel,
          span of "red",
          span of "green",
          span of "blue",
          sentinel
        )
      )
    }

    withClue("Reverse: the same elements move without re-mounting:") {
      colorBus.emit(colors.reverse)
      tracker.assertNoEvents.clear()
      expectNode(
        div.of(
          sentinel,
          span of "blue",
          span of "green",
          span of "red",
          sentinel,
          sentinel,
          span of "blue",
          span of "green",
          span of "red",
          sentinel
        )
      )
    }

    withClue("Emit an empty array:") {
      colorBus.emit(Array.empty[Color])
      tracker.assertEvents(
        _.unmounted("blue"),
        _.unmounted("green"),
        _.unmounted("red")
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

  it("onMountInsert returning arrays of components and of elements") {
    mount(div(
      onMountInsert(_ => colors),
      onMountInsert(_ => colors.map(c => span(c.label)))
    ))

    expectNode(
      div.of(
        sentinel,
        span of "red",
        span of "green",
        span of "blue",
        sentinel,
        sentinel,
        span of "red",
        span of "green",
        span of "blue",
        sentinel
      )
    )
  }

  it("inContext and when returning arrays") {
    mount(div(
      inContext(_ => colors.map(c => span(c.label))),
      inContext(_ => colors.map(c => cls(c.label + "-ctx"))),
      when(true)(colors.map(_.label)),
      when(true)(colors.map(c => cls(c.label + "-when"))),
      when(false)(colors),
      when(false)(colors.map(c => cls(c.label + "-not")))
    ))

    expectNode(
      div.of(
        cls is "red-ctx green-ctx blue-ctx red-when green-when blue-when",
        span of "red",
        span of "green",
        span of "blue",
        "red",
        "green",
        "blue"
      )
    )
  }

  it("web component slot accepts an array of elements") {
    val colorSpans = colors.map(c => span(c.label))

    val button = ButtonElement.of(
      _.slots.prefix(colorSpans)
    )

    mount(div(button))

    button.ref.outerHTML shouldBe (
      "<sl-button>" +
        """<span slot="prefix">red</span>""" +
        """<span slot="prefix">green</span>""" +
        """<span slot="prefix">blue</span>""" +
        "</sl-button>"
    )
  }

  // -- Every invariant collection type in every context --

  it("scala.Array in every collection context") {
    assertCollectionContexts(
      strings = Array("a", "b"),
      elements = Array(span("el")),
      components = Array(Color("comp")),
      setters = Array(cls("setter")),
      mixedSetters = Array(cls("mixed"), title("t")),
      asSetter = Array(cls("as-setter")),
      mountSetter = onMountSet(_ => Array(cls("mount"))),
      childrenMod = children <-- Val(Array(span("children"))),
      insertMod = onMountInsert(_ => Array(span("insert")))
    )
  }

  it("js.Array in every collection context") {
    assertCollectionContexts(
      strings = js.Array("a", "b"),
      elements = js.Array(span("el")),
      components = js.Array(Color("comp")),
      setters = js.Array(cls("setter")),
      mixedSetters = js.Array(cls("mixed"), title("t")),
      asSetter = js.Array(cls("as-setter")),
      mountSetter = onMountSet(_ => js.Array(cls("mount"))),
      childrenMod = children <-- Val(js.Array(span("children"))),
      insertMod = onMountInsert(_ => js.Array(span("insert")))
    )
  }

  it("ew.JsArray in every collection context") {
    assertCollectionContexts(
      strings = ew.JsArray("a", "b"),
      elements = ew.JsArray(span("el")),
      components = ew.JsArray(Color("comp")),
      setters = ew.JsArray(cls("setter")),
      mixedSetters = ew.JsArray(cls("mixed"), title("t")),
      asSetter = ew.JsArray(cls("as-setter")),
      mountSetter = onMountSet(_ => ew.JsArray(cls("mount"))),
      childrenMod = children <-- Val(ew.JsArray(span("children"))),
      insertMod = onMountInsert(_ => ew.JsArray(span("insert")))
    )
  }

  it("ew.JsVector in every collection context") {
    assertCollectionContexts(
      strings = ew.JsVector("a", "b"),
      elements = ew.JsVector(span("el")),
      components = ew.JsVector(Color("comp")),
      setters = ew.JsVector(cls("setter")),
      mixedSetters = ew.JsVector(cls("mixed"), title("t")),
      asSetter = ew.JsVector(cls("as-setter")),
      mountSetter = onMountSet(_ => ew.JsVector(cls("mount"))),
      childrenMod = children <-- Val(ew.JsVector(span("children"))),
      insertMod = onMountInsert(_ => ew.JsVector(span("insert")))
    )
  }

  /** The arguments are typed as `Modifier` / `Setter`, so that each call site
    * checks that the conversion from its collection type compiles.
    */
  private def assertCollectionContexts(
    strings: Modifier[Div],
    elements: Modifier[Div],
    components: Modifier[Div],
    setters: Modifier[Div],
    mixedSetters: Modifier[Div],
    asSetter: Setter[Div],
    mountSetter: Modifier[Div],
    childrenMod: Modifier[Div],
    insertMod: Modifier[Div]
  ): Unit = {
    withClue("Collections of setters combine into a Setter, even where a Modifier is expected:") {
      assert(setters.isInstanceOf[Setter[_]], s"setters: got ${setters.getClass.getName}")
      assert(mixedSetters.isInstanceOf[Setter[_]], s"mixedSetters: got ${mixedSetters.getClass.getName}")
    }

    val el = div(
      strings,
      elements,
      components,
      setters,
      mixedSetters,
      asSetter,
      mountSetter,
      childrenMod,
      insertMod
    )

    mount(el)

    expectNode(
      div.of(
        cls is "setter mixed as-setter mount",
        title is "t",
        "a",
        "b",
        span of "el",
        span of "comp",
        sentinel,
        span of "children",
        sentinel,
        sentinel,
        span of "insert",
        sentinel
      )
    )
  }
}
