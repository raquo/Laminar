package com.raquo.laminar.tests

import com.raquo.laminar.api._
import com.raquo.laminar.utils.UnitSpec

/** Laminar's implicits can be imported via `import com.raquo.laminar.api._` (a package
  * object) instead of `import com.raquo.laminar.api.L._`. In Scala 2, implicit resolution
  * has failed under one import style but not the other, so this covers the basic and
  * collection conversions under this import style. See also `ArrayCollectionsSpec`.
  */
class ApiImportCollectionsSpec extends UnitSpec {

  it("text, numbers, elements, and collections of them") {
    val el = L.div(
      "text",
      1,
      L.span("element"),
      List("list-a", "list-b"),
      Array("array-a", "array-b"),
      List(L.span("list-span")),
      Array(L.span("array-span")),
      L.svg.svg(L.svg.text("svg-text")),
      L.mathml.mathTag(L.mathml.mi("mathml-text"))
    )

    mount(el)

    expectNode(
      L.div.of(
        "text",
        "1",
        L.span of "element",
        "list-a",
        "list-b",
        "array-a",
        "array-b",
        L.span of "list-span",
        L.span of "array-span",
        L.svg.svg of (L.svg.text of "svg-text"),
        L.mathml.mathTag of (L.mathml.mi of "mathml-text")
      )
    )
  }

  it("collections of setters, as modifiers and as Setter-s") {
    val asSetter: L.Setter[L.Div] = Array(L.cls("array-setter"), L.title("t"))

    val el = L.div(
      List(L.cls("list")),
      Array(L.cls("array")),
      asSetter,
      L.onMountSet(_ => Array(L.cls("mount")))
    )

    mount(el)

    expectNode(
      L.div.of(
        L.cls is "list array array-setter mount",
        L.title is "t"
      )
    )
  }

  it("children <-- and onMountInsert with arrays") {
    val el = L.div(
      L.children <-- L.Val(Array(L.span("children"))),
      L.onMountInsert(_ => Array(L.span("insert")))
    )

    mount(el)

    expectNode(
      L.div.of(
        sentinel,
        L.span of "children",
        sentinel,
        sentinel,
        L.span of "insert",
        sentinel
      )
    )
  }
}
