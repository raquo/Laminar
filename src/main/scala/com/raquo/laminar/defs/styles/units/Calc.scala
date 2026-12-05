package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.DerivedStyleBuilder

trait Calc[DSP[_]] { this: DerivedStyleBuilder[DSP] =>

  /** Wrap the provided expression in CSS calc() function.
    *
    * The expression is validated so that it can't escape `calc()`, which rejects some
    * valid but rare syntax, see `encodeCalcValue` in [[DerivedStyleBuilder]]. To use such
    * syntax, set the whole value without validation: `width := "calc(...)"`.
    * Validation doesn't make arbitrary input sensible: for untrusted input, interpolate
    * numbers, e.g. `width.calc := "100% - " + gap + "px"`.
    *
    * Invalid expressions: props like `width.calc` report a `DomError` and keep the
    * previous value, whereas `style.calc(...)` and `(width.calc := ...).cssValue` throw,
    * having nowhere to report.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/calc()
    */
  lazy val calc: DSP[String] = derivedStyle(exp => s"calc(${encodeCalcValue(exp)})")

  /** The smallest of the provided comma-separated values, e.g. `"50%, 300px"`.
    * Arguments are validated like [[calc]]'s.
    *
    * `width.minOf := ...` sets `width: min(...)`. It's not the `min-width` prop.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/min
    */
  lazy val minOf: DSP[String] = derivedStyle(args => s"min(${encodeCalcValue(args)})")

  /** The largest of the provided comma-separated values, e.g. `"50%, 300px"`.
    * Arguments are validated like [[calc]]'s.
    *
    * `width.maxOf := ...` sets `width: max(...)`. It's not the `max-width` prop.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/max
    */
  lazy val maxOf: DSP[String] = derivedStyle(args => s"max(${encodeCalcValue(args)})")

  /** The preferred value, clamped between the min and max values.
    * Arguments are `"min, preferred, max"`, e.g. `"1rem, 2.5vw, 2rem"`.
    * Arguments are validated like [[calc]]'s.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/clamp
    */
  lazy val clamp: DSP[String] = derivedStyle(args => s"clamp(${encodeCalcValue(args)})")
}
