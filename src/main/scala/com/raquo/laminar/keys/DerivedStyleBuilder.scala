package com.raquo.laminar.keys

import com.raquo.ew._
import com.raquo.laminar.domapi.DomError
import com.raquo.laminar.keys.DerivedStyleBuilder._

import scala.scalajs.js

trait DerivedStyleBuilder[DSP[_]] {

  protected def derivedStyle[InputV](encode: InputV => String): DSP[InputV]

  /** Throws a [[DomError]] of kind [[DomError.InvalidStyleValue]] on invalid names.
    * `DomApi.setDerivedStyle` reports it instead of throwing.
    */
  protected def encodeVarName(cssVarName: String): String = {
    if (simplifiedVarNamePattern.test(cssVarName)) {
      cssVarName
    } else {
      throw new DomError(
        DomError.InvalidStyleValue,
        s"Can not use `$cssVarName` as a CSS var name: expected `--` followed by ASCII letters, digits, `-` or `_`"
      )
    }
  }

  /** Wraps the URL in a CSS string, which `)`, `;` etc. can't end early. Only `"`, `\` and
    * line breaks could, so we CSS-escape them. The browser unescapes them before parsing
    * the URL, so the URL means the same as the input.
    *
    * @see https://www.w3.org/TR/css-values-4/#urls
    * @see https://www.w3.org/TR/css-syntax-3/#consume-string-token
    */
  protected def encodeUrlValue(url: String): String = {
    val escaped = url.ew.replace(urlReplacePattern, urlReplacer).str
    s""""$escaped"""" // #Note output is wrapped in double quotes
  }

  /** Validates the arguments of a CSS function that takes plain CSS syntax, like `calc()`
    * or the gradients, so that they can't end the function early and add more syntax to
    * the style value, e.g. `red), url(https://evil.example/x`. This only keeps the value
    * contained inside the function, it doesn't check that the value is valid CSS.
    *
    * We allow a conservative subset of CSS syntax: ASCII letters and digits, whitespace,
    * `, . % # + - * / _`, balanced parentheses, and `[...]` containing only names, like
    * the grid line names in `repeat(2, [col] 1fr)`. This rejects some valid but rare or
    * new syntax, e.g. strings, comments, escapes, non-ASCII names, and the `:;<>=` of
    * `if()` and typed `attr()`. Allowing exactly what can't end the function would need
    * a complex CSS tokenizer.
    *
    * As an escape hatch, users can build their `calc(...)` strings manually.
    *
    * Throws a [[DomError]] of kind [[DomError.InvalidStyleValue]] on invalid values.
    * `DomApi.setDerivedStyle` reports it instead of throwing.
    *
    * @see https://www.w3.org/TR/css-values-4/#calc-syntax
    * @see https://www.w3.org/TR/css-images-4/#gradients
    */
  protected def encodeCalcValue(exp: String): String = {
    calcValueError(exp).foreach { error =>
      throw new DomError(
        DomError.InvalidStyleValue,
        s"Can not use `$exp` in a CSS function: $error"
      )
    }
    exp
  }

  // JSDOM does not support window.CSS yet, so we can't really use it: https://github.com/jsdom/jsdom/issues/3991
  // Note that this escaping is intended for escaping class names and IDs, it's overkill (but I think safe?) for other CSS purposes.
  // protected def cssEscape(css: String): String = {
  //   dom.window.asInstanceOf[js.Dynamic].selectDynamic("CSS").applyDynamic("escape")(css).asInstanceOf[String]
  // }
}

object DerivedStyleBuilder {

  /** For simplicity, this pattern for CSS var names disallows some valid characters,
    * specifically:
    *  - non-ASCII characters
    *  - invalid characters even if they're escaped with `\`
    *
    * @see https://www.w3.org/TR/css-variables-1/#custom-property
    */
  private val simplifiedVarNamePattern = js.RegExp("^--[a-zA-Z0-9_-]+$")

  /** Allowed in [[DerivedStyleBuilder.encodeCalcValue]] in addition to
    * ASCII letters and digits.
    *
    * Includes CSS whitespace: https://www.w3.org/TR/css-syntax-3/#whitespace
    */
  private val calcAllowedSymbols = " \t\n\r\f,.%#()+-*/_"

  /** Whether [[DerivedStyleBuilder.encodeCalcValue]] allows the character.
    *
    * Not from a spec: a subset of CSS syntax that covers calc and gradient arguments,
    * incl. numbers, units, operators, hex colors and nested functions like `rgb()`.
    */
  private def isAllowedCalcChar(c: Char): Boolean = {
    (c >= 'a' && c <= 'z') ||
      (c >= 'A' && c <= 'Z') ||
      (c >= '0' && c <= '9') ||
      calcAllowedSymbols.indexOf(c.toInt) >= 0
  }

  /** See [[DerivedStyleBuilder.encodeCalcValue]] for validation contract.
    *
    * Basically we check `exp` to make sure that it can't break out of `calc()`.
    * This means we may reject some valid (but uncommon) values.
    *
    * @return None if the value is valid, or a description of its first error.
    */
  private def calcValueError(exp: String): Option[String] = {
    var error: Option[String] = None
    var depth = 0
    var inBrackets = false
    var i = 0
    while (error.isEmpty && i < exp.length) {
      exp.charAt(i) match {
        // Only names are allowed inside `[...]`, so it can't hide or add parentheses.
        case c if inBrackets =>
          if (c == ']') {
            inBrackets = false
          } else if (!isAllowedLineNameChar(c)) {
            error = Some(s"character `${showCharForMessage(c)}` is not allowed in `[...]`")
          }
        case '[' =>
          inBrackets = true
        case ']' =>
          error = Some("unmatched `]`")
        case '(' =>
          depth += 1
          // An unquoted `url(` token ends at its first `)`, ignoring any `(` inside it,
          // which would throw off the depth count. Calc and gradients never need it.
          // See https://www.w3.org/TR/css-syntax-3/#consume-url-token
          if (i >= 3 && exp.substring(i - 3, i).equalsIgnoreCase("url")) {
            error = Some("`url(` is not allowed")
          }
        case ')' =>
          depth -= 1
          if (depth < 0) {
            error = Some("unmatched `)`")
          }
        // Comments could hide parens from the depth count.
        // See https://www.w3.org/TR/css-syntax-3/#consume-comments
        case '*' if i > 0 && exp.charAt(i - 1) == '/' =>
          error = Some("comments are not allowed")
        case c if !isAllowedCalcChar(c) =>
          error = Some(s"character `${showCharForMessage(c)}` is not allowed")
        case _ =>
          ()
      }
      i += 1
    }
    if (error.isEmpty && inBrackets) {
      Some("unclosed `[`")
    } else if (error.isEmpty && depth > 0) {
      Some("unclosed `(`")
    } else {
      error
    }
  }

  /** Whether `encodeCalcValue` allows the character `c` inside `[...]`. Grid line names
    * are identifiers, so this is a subset of identifier characters, plus whitespace.
    */
  private def isAllowedLineNameChar(c: Char): Boolean = {
    (c >= 'a' && c <= 'z') ||
      (c >= 'A' && c <= 'Z') ||
      (c >= '0' && c <= '9') ||
      " \t\n\r\f-_".indexOf(c.toInt) >= 0
  }

  /** Finds the characters that could end a CSS string early in `url("str")` */
  private val urlReplacePattern = new js.RegExp("[\"\n\r\f\\\\]", flags = "g")

  /** CSS-escapes things found by `urlReplacePattern`. Line breaks need hex escapes, e.g.
    * `\a ` for U+000A (`\n`): the CSS parser turns them back into the original
    * character. A hex escape's trailing space is part of the escape, so it's not added
    * to the URL. These escapes only mean something to the CSS parser.
    *
    * @see https://www.w3.org/TR/css-syntax-3/#consume-escaped-code-point
    */
  private val urlReplacer: js.Function1[String, String] = {
    case "\"" => "\\\""
    case "\\" => "\\\\"
    case "\n" => "\\a "
    case "\r" => "\\d "
    case "\f" => "\\c "
  }

  /** Shows characters other than printable ASCII as JS-style unicode escapes, so that
    * the error message shows control characters, zero-width spaces, bidi overrides etc.
    *
    * ASCII only: checking Unicode categories (`Character.getType`) would add large tables
    * to every app's bundle, just for error messages.
    */
  private def showCharForMessage(c: Char): String = {
    if (c >= ' ' && c <= '~') {
      c.toString
    } else {
      "\\u" + ("000" + Integer.toHexString(c.toInt).toUpperCase).takeRight(4)
    }
  }
}
