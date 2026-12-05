package com.raquo.laminar.tests.basic

import com.raquo.laminar.api.L.style
import com.raquo.laminar.api.StyleUnitsApi.StyleEncoder
import com.raquo.laminar.domapi.DomError
import com.raquo.laminar.keys.DerivedStyleBuilder
import com.raquo.laminar.utils.UnitSpec

/** Encoding and validation of user-provided values that derived style props wrap in CSS
  * functions, e.g. `url(...)`, `calc(...)`, `linear-gradient(...)`, `var(...)`.
  */
class DerivedStyleBuilderSpec extends UnitSpec {

  /** Exposes the protected encoders so that we can test them directly. */
  private object encoders extends DerivedStyleBuilder[StyleEncoder] {

    override protected def derivedStyle[A](encode: A => String): StyleEncoder[A] = {
      new StyleEncoder[A] {
        override def apply(v: A): String = encode(v)
      }
    }

    override def encodeCalcValue(exp: String): String = super.encodeCalcValue(exp)

    override def encodeUrlValue(url: String): String = super.encodeUrlValue(url)

    override def encodeVarName(cssVarName: String): String = super.encodeVarName(cssVarName)
  }

  /** Asserts that `encode` throws an `InvalidStyleValue` DomError, describing `error`. */
  private def assertInvalid(input: String, error: String)(encode: String => String): Unit = {
    withClue(s"input = `$input`: ") {
      val err = intercept[DomError](encode(input))
      assertEquals(err.kind, DomError.InvalidStyleValue)
      assert(err.description.endsWith(error), err.description)
    }
  }

  it("encodeCalcValue: passes valid values through unchanged") {
    List(
      "20px + 50%",
      "(100% - 2 * var(--gap)) / 3",
      "1e+3px - .5em",
      "to right, rgb(0 0 0 / 50%), #F0a 30%",
      "in oklch longer hue, color-mix(in srgb, red 40%, blue), env(safe-area-inset-top)",
      "from 45deg at 50% 50%,\n  red 0turn,\tblue 0.5turn"
    ).foreach { exp =>
      assertEquals(encoders.encodeCalcValue(exp), exp)
    }
  }

  it("encodeCalcValue: rejects characters that calc and gradients never need") {
    List(
      "\"", "'", "\\", ";", ":", "!", "@", "{", "}", "<", "&", "`", "|", "=", "?"
    ).foreach { c =>
      assertInvalid(s"1px $c 2px", s"character `$c` is not allowed")(encoders.encodeCalcValue)
    }

    // -- characters other than printable ASCII are shown as escapes in the error message

    List(
      "\u0000" -> "\\u0000",
      "\u000B" -> "\\u000B",
      "\u202E" -> "\\u202E",
      "\u00E4" -> "\\u00E4",
      "\uFFFD" -> "\\uFFFD"
    ).foreach { case (c, shown) =>
      assertInvalid(s"1px $c 2px", s"character `$shown` is not allowed")(encoders.encodeCalcValue)
    }

    // -- characters outside the BMP are checked as UTF-16 code units, so the first one is reported

    assertInvalid("1px \uD83D\uDE00", "character `\\uD83D` is not allowed")(encoders.encodeCalcValue)
  }

  it("encodeCalcValue: rejects `url(`, whose token would throw off the parentheses balance check") {
    // The browser ends the `url(a(b)` token at the first `)`, so this would end the gradient early
    assertInvalid("url(a(b)), url(//evil.example/x)", "`url(` is not allowed")(encoders.encodeCalcValue)
    assertInvalid("URL(x)", "`url(` is not allowed")(encoders.encodeCalcValue)
    assertInvalid("red, Url(x)", "`url(` is not allowed")(encoders.encodeCalcValue)
  }

  it("encodeCalcValue: rejects unbalanced parentheses, so the value can't end the function early") {
    assertInvalid("red), url(x", "unmatched `)`")(encoders.encodeCalcValue)
    assertInvalid("red), url(x)", "unmatched `)`")(encoders.encodeCalcValue)
    assertInvalid("(1px) + 2px)", "unmatched `)`")(encoders.encodeCalcValue)
    assertInvalid("rgb(0 0 0", "unclosed `(`")(encoders.encodeCalcValue)
  }

  it("encodeCalcValue: rejects comments, which could hide parentheses from the balance check") {
    assertInvalid("/* ( */), url(x", "comments are not allowed")(encoders.encodeCalcValue)
    assertInvalid("1px /*", "comments are not allowed")(encoders.encodeCalcValue)

    // -- `/` and `*` are fine on their own

    assertEquals(encoders.encodeCalcValue("1px * 2 / 3"), "1px * 2 / 3")
    assertEquals(encoders.encodeCalcValue("1px*/2"), "1px*/2")
  }

  it("encodeCalcValue: allows names in brackets, for grid line names") {
    List(
      "3, [col-start] 1fr [col_end x2]",
      "auto-fill, [a] minmax(8rem, 1fr) [b]",
      "[\n  a\tb  ]",
      "2, minmax(1px, 2px) [a] (b)"
    ).foreach { exp =>
      assertEquals(encoders.encodeCalcValue(exp), exp)
    }

    // -- only names are allowed inside brackets, so they can't hide or add parentheses

    assertInvalid("[a ) b], url(x", "character `)` is not allowed in `[...]`")(encoders.encodeCalcValue)
    assertInvalid("[a ( b]", "character `(` is not allowed in `[...]`")(encoders.encodeCalcValue)
    assertInvalid("[[a]]", "character `[` is not allowed in `[...]`")(encoders.encodeCalcValue)
    assertInvalid("[a, b]", "character `,` is not allowed in `[...]`")(encoders.encodeCalcValue)
    assertInvalid("1fr [a", "unclosed `[`")(encoders.encodeCalcValue)
    assertInvalid("1fr ]", "unmatched `]`")(encoders.encodeCalcValue)
    assertInvalid("[a]), url(x", "unmatched `)`")(encoders.encodeCalcValue)
    assertInvalid("[a]url(x)", "`url(` is not allowed")(encoders.encodeCalcValue)
  }

  it("style.<grid track helpers> wrap and validate their arguments") {
    assertEquals(style.repeat("3, [col] 1fr"), "repeat(3, [col] 1fr)")
    assertEquals(style.minmax("100px, 1fr"), "minmax(100px, 1fr)")
    assertEquals(style.fitContent("300px"), "fit-content(300px)")
    assertEquals(style.fr(1), "1fr")
    assertEquals(style.span(2), "span 2")

    assertInvalid("3, 1fr), url(x", "unmatched `)`")(style.repeat)
    assertInvalid("[a ) b]", "character `)` is not allowed in `[...]`")(style.repeat)
  }

  it("style.calc and style.<gradient> throw on invalid values") {
    assertEquals(style.calc("100px + 50vh * 2%"), "calc(100px + 50vh * 2%)")
    assertInvalid("1px); color: red", "unmatched `)`")(style.calc)

    // -- all gradient helpers share one encoder, so testing one function is enough

    assertEquals(style.linearGradient("red, blue"), "linear-gradient(red, blue)")
    assertInvalid("red), url(x", "unmatched `)`")(style.linearGradient)
  }

  /** Parses `css` as one CSS string token, failing if the token ends before `css` does.
    * Returns the string's value, as the browser sees it.
    *
    * @see https://www.w3.org/TR/css-syntax-3/#consume-string-token
    */
  private def decodeCssString(css: String): String = {
    def isHexDigit(c: Char): Boolean = {
      (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')
    }
    def isNewline(c: Char): Boolean = c == '\n' || c == '\r' || c == '\f'

    assert(css.headOption.contains('"'), s"Does not start with a quote: `$css`")
    val result = new StringBuilder
    var i = 1
    var closed = false
    while (!closed) {
      assert(i < css.length, s"No closing quote: `$css`")
      val c = css.charAt(i)
      if (c == '"') {
        assert(i == css.length - 1, s"String ended early, at index $i: `$css`")
        closed = true
      } else if (isNewline(c)) {
        fail(s"Unescaped line break at index $i: `$css`")
      } else if (c == '\\') {
        assert(i + 1 < css.length && !isNewline(css.charAt(i + 1)), s"Bad escape at index $i: `$css`")
        val hexDigits = css.drop(i + 1).takeWhile(isHexDigit).take(6)
        if (hexDigits.nonEmpty) {
          result.appendAll(Character.toChars(Integer.parseInt(hexDigits, 16)))
          i += 1 + hexDigits.length
          // A single whitespace after a hex escape is part of the escape
          if (i < css.length && (css.charAt(i) == ' ' || css.charAt(i) == '\t' || isNewline(css.charAt(i)))) {
            i += 1
          }
        } else {
          result.append(css.charAt(i + 1))
          i += 2
        }
      } else if (c == '\u0000') {
        // CSS can't represent NUL: the browser replaces it with U+FFFD before parsing
        result.append('\uFFFD')
        i += 1
      } else {
        result.append(c)
        i += 1
      }
    }
    result.toString
  }

  it("encodeUrlValue: wraps the value in double quotes, and CSS-escapes what could end it early") {
    assertEquals(encoders.encodeUrlValue("https://example.com?q=test&foo-bar"), "\"https://example.com?q=test&foo-bar\"")
    assertEquals(encoders.encodeUrlValue("a\"b\\c"), "\"a\\\"b\\\\c\"")
    assertEquals(encoders.encodeUrlValue("a\nb\rc\fd"), "\"a\\a b\\d c\\c d\"")

    // -- single quotes, parens, semicolons etc. are harmless inside a double-quoted string

    assertEquals(encoders.encodeUrlValue("example'.com/(x); y"), "\"example'.com/(x); y\"")
  }

  it("encodeUrlValue: the output is always one CSS string, whose value is the input") {
    List(
      "\"",
      "\\",
      "x\\",
      "\\\"",
      "\\a x",
      "a\nb\rc\fd",
      "a\r\nb",
      "a\n1",
      "\"); background: url(evil); x: (\"",
      "/* \" */ ) ; { } [ ] ' ` @ !",
      "\uD83D\uDE00 \u202E ä",
      "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg'%3E%3C/svg%3E"
    ).foreach { url =>
      withClue(s"url = `$url`: ") {
        assertEquals(decodeCssString(encoders.encodeUrlValue(url)), url)
      }
    }

    // -- CSS can't represent NUL, so it's still contained, but becomes U+FFFD

    // Browsers do the same to lone surrogates, which `decodeCssString` doesn't model

    assertEquals(decodeCssString(encoders.encodeUrlValue("a\u0000b")), "a\uFFFDb")
  }

  it("url helper encodes its argument") {
    assertEquals(style.url("https://example.com\"\\\n); evil"), "url(\"https://example.com\\\"\\\\\\a ); evil\")")
  }

  it("encodeVarName: accepts simple var names, and throws on anything else") {
    assertEquals(encoders.encodeVarName("--var-name_1"), "--var-name_1")
    assertEquals(style.cssVar("--var-name"), "var(--var-name)")

    // --

    List("var-name", "--", "--var-name); evil", "--näme", "--a b").foreach { name =>
      assertInvalid(name, "expected `--` followed by ASCII letters, digits, `-` or `_`")(encoders.encodeVarName)
    }
    assertInvalid("--a)", "expected `--` followed by ASCII letters, digits, `-` or `_`")(style.cssVar)
  }
}
