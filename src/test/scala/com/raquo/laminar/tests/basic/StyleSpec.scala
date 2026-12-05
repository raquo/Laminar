package com.raquo.laminar.tests.basic

import com.raquo.laminar.api.L._
import com.raquo.laminar.domapi.DomError
import com.raquo.laminar.utils.UnitSpec

import scala.scalajs.js.|
import scala.util.Random

class StyleSpec extends UnitSpec {

  it("sets static styles") {
    val expectedHeight = s"${1 + Random.nextInt(15)}px"
    val expectedWidth = s"${15 + Random.nextInt(7)}px"

    assert(display.block.value == "block")
    assert(display.inline.value == "inline")

    mount("div [display.block]", div(display.block))
    expectNode(div.of(display is "block"))
    unmount()

    mount("div [display := inline]", div(display := "inline"))
    expectNode(div.of(display is "inline"))
    unmount()

    mount(
      "div [width, height]",
      div(
        width := expectedWidth,
        height := expectedHeight
      )
    )
    expectNode(
      div.of(
        width is expectedWidth,
        height is expectedHeight
      )
    )
    unmount()
  }

  it("sets derived styles") {
    val expectedHeightNum = 1 + Random.nextInt(15)
    val expectedWidthNum = 15 + Random.nextInt(7)
    val expectedHeight = s"${expectedHeightNum}px"
    val expectedWidth = s"${expectedWidthNum}px"

    mount(
      "span [width.px, height.px] as int",
      span(
        width.px := expectedWidthNum,
        height.px := expectedHeightNum
      )
    )
    expectNode(
      span.of(
        width is expectedWidth,
        height is expectedHeight
      )
    )
    unmount()

    mount(
      "span [width.px, height.px] as double",
      span(
        width.px := expectedWidthNum.toDouble,
        height.px := expectedHeightNum.toDouble
      )
    )
    expectNode(
      span.of(
        width is expectedWidth,
        height is expectedHeight
      )
    )
    unmount()

    // #TODO[Test] jsdom seems to behave differently from browsers when
    //  it comes to URLs (especially those with special characters that
    //  need escaping), so I can't test this fully here

    assertEquals(style.url("""example'.com"""), """url("example'.com")""")
    assertEquals(style.url("""example".com"""), """url("example\".com")""")
    assertEquals(style.url("""exa\mple.com\"""), """url("exa\\mple.com\\")""")

    mount(
      "span [backgroundImage.url]",
      span(
        backgroundImage.url := "example.jpg",
      )
    )
    expectNode(
      span.of(
        backgroundImage is """url("example.jpg")"""
      )
    )
    unmount()
  }

  it("gradient units") {
    val angleVar = Var(90)

    mount(
      "span [backgroundImage.linearGradient <--]",
      span(
        backgroundImage.linearGradient <-- angleVar.signal.map(a => s"${a}deg, red, blue"),
      )
    )
    expectNode(
      span.of(
        backgroundImage is "linear-gradient(90deg, red, blue)"
      )
    )

    // --

    angleVar.set(45)
    expectNode(
      span.of(
        backgroundImage is "linear-gradient(45deg, red, blue)"
      )
    )
    unmount()
  }

  it("calc, minOf, maxOf and clamp wrap their arguments in the corresponding CSS function") {
    assertEquals(style.minOf("50%, 300px"), "min(50%, 300px)")
    assertEquals(style.maxOf("50%, 300px"), "max(50%, 300px)")
    assertEquals(style.clamp("1rem, 2.5vw, 2rem"), "clamp(1rem, 2.5vw, 2rem)")

    // --

    // #Note jsdom drops min(), max() and clamp() values, so we can't mount these
    assertEquals((width.minOf := "50%, 300px").cssValue, "min(50%, 300px)")
    assertEquals((height.maxOf := "10px, 2em").cssValue, "max(10px, 2em)")
    assertEquals((maxWidth.clamp := "1rem, 50%, 2rem").cssValue, "clamp(1rem, 50%, 2rem)")

    // -- minOf, maxOf and clamp validate their arguments like calc

    List[String => String](style.minOf, style.maxOf, style.clamp).foreach { encode =>
      val err = intercept[DomError](encode("1px), url(x"))
      assertEquals(err.kind, DomError.InvalidStyleValue)
    }
  }

  it("grid container styles") {
    mount(
      "div [grid container]",
      div(
        display.grid,
        gridTemplateColumns.repeat := "3, 1fr",
        gridTemplateRows := "[header] auto [main] 1fr",
        gridTemplateAreas := "\"head head\" \"nav main\"",
        gridAutoRows.minmax := "100px, auto",
        gridAutoFlow.rowDense,
        justifyItems.legacyCenter,
        placeContent.spaceBetween
      )
    )
    expectNode(
      div.of(
        display is "grid",
        gridTemplateColumns is "repeat(3, 1fr)",
        gridTemplateRows is "[header] auto [main] 1fr",
        gridTemplateAreas is "\"head head\" \"nav main\"",
        gridAutoRows is "minmax(100px, auto)",
        gridAutoFlow is "row dense",
        justifyItems is "legacy center",
        placeContent is "space-between"
      )
    )
    unmount()
  }

  it("grid item styles") {
    val spanVar = Var(2)

    mount(
      "div [grid item]",
      div(
        gridColumn.span <-- spanVar.signal,
        gridRowStart := -1,
        gridArea := "main",
        justifySelf.right,
        placeSelf.center
      )
    )
    expectNode(
      div.of(
        gridColumn is "span 2",
        gridRowStart is "-1",
        gridArea is "main",
        justifySelf is "right",
        placeSelf is "center"
      )
    )

    // --

    spanVar.set(3)
    expectNode(
      div.of(
        gridColumn is "span 3",
        gridRowStart is "-1",
        gridArea is "main",
        justifySelf is "right",
        placeSelf is "center"
      )
    )
    unmount()
  }

  it("grid track helpers report invalid values and keep the previous value") {
    val repeatBus = new EventBus[String]

    withClue("valid value:") {
      mount(
        "div [gridTemplateColumns.repeat <--]",
        div(
          gridTemplateColumns.repeat <-- repeatBus.events
        )
      )
      repeatBus.emit("2, [col] 1fr")
      expectNode(
        div.of(
          gridTemplateColumns is "repeat(2, [col] 1fr)"
        )
      )
    }

    withClue("invalid value:") {
      withCollectedAirstreamErrors { errors =>
        repeatBus.emit("2, [a;b] 1fr")
        assertEquals(
          errors.map(_.getMessage).toList,
          List(
            "InvalidStyleValue: Can not set `grid-template-columns` on `div`: Can not use `2, [a;b] 1fr` in a CSS function: character `;` is not allowed in `[...]`"
          )
        )
      }
      expectNode(
        div.of(
          gridTemplateColumns is "repeat(2, [col] 1fr)"
        )
      )
    }

    unmount()
  }

  it("color functions snap alpha within rounding error of 0 or 1, and omit opaque alpha") {
    assertEquals(style.oklch(0.7, 0.1, 200, 0.5), "oklch(0.7 0.1 200 / 0.5)")
    assertEquals(style.oklch(0.7, 0.1, 200, 1 - 1e-12), "oklch(0.7 0.1 200)")
    assertEquals(style.hsl(10, 20, 30, 1e-12), "hsl(10 20% 30% / 0)")
    assertEquals(style.rgb(1, 2, 3, 1.5), "rgb(1 2 3)")

    // -- comma syntax always prints alpha

    assertEquals(style.hsla(10, 20, 30, 1e-12), "hsla(10, 20%, 30%, 0)")
    assertEquals(style.rgba(1, 2, 3, 1 - 1e-12), "rgba(1, 2, 3, 1)")
    assertEquals(style.rgba(1, 2, 3, -0.5), "rgba(1, 2, 3, 0)")
  }

  it("invalid derived style values are reported instead of thrown, and keep the previous value") {
    val gradientBus = new EventBus[String]

    withClue("`:=` with an invalid value does not set the style:") {
      withCollectedAirstreamErrors { errors =>
        mount(
          "span [backgroundImage.linearGradient <--, maskImage.linearGradient :=]",
          span(
            backgroundImage.linearGradient <-- gradientBus.events,
            maskImage.linearGradient := "red), url(x",
            "hello"
          )
        )
        assertEquals(
          errors.map(_.getMessage).toList,
          List(
            "InvalidStyleValue: Can not set `mask-image` on `span`: Can not use `red), url(x` in a CSS function: unmatched `)`"
          )
        )
      }
      expectNode(
        span.of(
          backgroundImage.isEmpty,
          maskImage.isEmpty,
          "hello"
        )
      )
    }

    withClue("`<--` with a valid value:") {
      gradientBus.emit("red, blue")
      expectNode(
        span.of(
          backgroundImage is "linear-gradient(red, blue)",
          maskImage.isEmpty,
          "hello"
        )
      )
    }

    withClue("`<--` with an invalid value keeps the previous value:") {
      withCollectedAirstreamErrors { errors =>
        gradientBus.emit("red), url(x")
        assertEquals(
          errors.map(_.getMessage).toList,
          List(
            "InvalidStyleValue: Can not set `background-image` on `span`: Can not use `red), url(x` in a CSS function: unmatched `)`"
          )
        )
      }
      expectNode(
        span.of(
          backgroundImage is "linear-gradient(red, blue)",
          maskImage.isEmpty,
          "hello"
        )
      )
    }

    unmount()
  }

  it("invalid values are also reported for `.maybe`, `cssVar`, and a later `:=` on the same prop") {
    val maybeGradientBus = new EventBus[Option[String]]
    val el = span(
      backgroundImage.linearGradient.maybe <-- maybeGradientBus.events,
      color.cssVar := "--fg",
      "hello"
    )
    mount("span [backgroundImage.linearGradient.maybe <--, color.cssVar :=]", el)
    expectNode(
      span.of(
        backgroundImage.isEmpty,
        color is "var(--fg)",
        "hello"
      )
    )

    withClue("`.maybe <--` with a valid value:") {
      maybeGradientBus.emit(Some("red, blue"))
      expectNode(
        span.of(
          backgroundImage is "linear-gradient(red, blue)",
          color is "var(--fg)",
          "hello"
        )
      )
    }

    withClue("`.maybe <--` with an invalid value keeps the previous value:") {
      withCollectedAirstreamErrors { errors =>
        maybeGradientBus.emit(Some("red), url(x"))
        assertEquals(
          errors.map(_.getMessage).toList,
          List(
            "InvalidStyleValue: Can not set `background-image` on `span`: Can not use `red), url(x` in a CSS function: unmatched `)`"
          )
        )
      }
      expectNode(
        span.of(
          backgroundImage is "linear-gradient(red, blue)",
          color is "var(--fg)",
          "hello"
        )
      )
    }

    withClue("`.maybe <--` with None removes the style:") {
      maybeGradientBus.emit(None)
      expectNode(
        span.of(
          backgroundImage.isEmpty,
          color is "var(--fg)",
          "hello"
        )
      )
    }

    withClue("a later invalid `cssVar :=` keeps the previous value:") {
      withCollectedAirstreamErrors { errors =>
        el.amend(
          color.cssVar := "--a b"
        )
        assertEquals(
          errors.map(_.getMessage).toList,
          List(
            "InvalidStyleValue: Can not set `color` on `span`: Can not use `--a b` as a CSS var name: expected `--` followed by ASCII letters, digits, `-` or `_`"
          )
        )
      }
      expectNode(
        span.of(
          backgroundImage.isEmpty,
          color is "var(--fg)",
          "hello"
        )
      )
    }

    unmount()
  }

  it("invalid values are silently ignored if shouldReportDomErrors is false") {
    val gradientBus = new EventBus[String]
    mount(
      "span [backgroundImage.linearGradient <--]",
      span(
        backgroundImage.linearGradient <-- gradientBus.events,
        "hello"
      )
    )

    withClue("valid value:") {
      gradientBus.emit("red, blue")
      expectNode(
        span.of(
          backgroundImage is "linear-gradient(red, blue)",
          "hello"
        )
      )
    }

    withClue("invalid value keeps the previous value, and reports nothing:") {
      withCollectedAirstreamErrors { errors =>
        try {
          DomApi.shouldReportDomErrors = false
          gradientBus.emit("red), url(x")
        } finally {
          DomApi.shouldReportDomErrors = true
        }
        assertEquals(errors.toList, Nil)
      }
      expectNode(
        span.of(
          backgroundImage is "linear-gradient(red, blue)",
          "hello"
        )
      )
    }

    unmount()
  }

  it("cssValue of a derived style setter throws on invalid values, having nowhere to report") {
    assertEquals((width.calc := "1px + 2px").cssValue, "calc(1px + 2px)")

    // --

    List[() => String](
      () => (width.calc := "1px); color: red").cssValue,
      () => (backgroundImage.linearGradient := "red), url(x").cssValue,
      () => (color.cssVar := "--a b").cssValue
    ).foreach { getCssValue =>
      withCollectedAirstreamErrors { errors =>
        val err = intercept[DomError](getCssValue())
        assertEquals(err.kind, DomError.InvalidStyleValue)
        assertEquals(errors.toList, Nil)
      }
    }
  }

  it("css vars") {
    mount(
      div(backgroundColor.cssVar("--my-bg-color"))
    )
    expectNode(
      div of (
        backgroundColor is "var(--my-bg-color)"
      )
    )
  }

  it("type safety") {

    assertEquals((columnSpan := 2).value: Int | String, 2)
    assertEquals((flexGrow := 12.5).value: Double | String, 12.5)

    assertEquals((columnSpan := "none").value: Int | String, "none")
    assertEquals((flexGrow := "inherit").value: Double | String, "inherit")

    // #nc
    // val sp: StyleProp[?] = display
    // val sp2: StyleProp[?] = flexGrow
    // enrichStyleProp(sp) := "foo"
    // sp.typeCompat := "inherit"
    // sp2.typeCompat := "inherit"
    // sp.maybe

    // val fakeStyle = background.asInstanceOf[StyleProp[Double | String] with units.Color[StyleSetter[Double | String], DerivedStyleProp]]
    // flexGrow2.rgb(1, 2, 3).key

    // styleProp()
  }

  // #TODO[Test] Safari seemed to work in practice, but jsdom does not seem to support prefixes
  // it("sets styles with prefixes") {
  //
  //  val el = span(
  //    backgroundClip.withPrefixes(_.webkit) := "text",
  //  )
  //
  //  mount("opacity", el)
  //  expectNode(
  //    span.of(
  //      backgroundClip is "text",
  //      customStyle("-webkit-background-clip") is "text",
  //      customStyle("-moz-background-clip") is "text"
  //    )
  //  )
  // }
}
