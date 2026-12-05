package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.DerivedStyleBuilder

/** Each of these accepts the comma-separated arguments of the corresponding CSS function,
  * e.g. `backgroundImage.linearGradient := "to right, red, blue 30%"`
  *
  * Arguments are validated like [[Calc.calc]]'s, with the same limitations. To skip
  * validation, set the whole value: `backgroundImage := "linear-gradient(...)"`.
  *
  * Invalid arguments (see `encodeCalcValue` in [[DerivedStyleBuilder]]): props like
  * `backgroundImage.linearGradient` report a `DomError` and keep the previous value,
  * whereas `style.linearGradient(...)` and
  * `(backgroundImage.linearGradient := ...).cssValue` throw, having nowhere to report.
  *
  * @see https://developer.mozilla.org/en-US/docs/Web/CSS/gradient
  */
trait Gradient[DSP[_]] { this: DerivedStyleBuilder[DSP] =>

  /** @see https://developer.mozilla.org/en-US/docs/Web/CSS/gradient/linear-gradient */
  lazy val linearGradient: DSP[String] = gradientStyle("linear-gradient")

  /** @see https://developer.mozilla.org/en-US/docs/Web/CSS/gradient/repeating-linear-gradient */
  lazy val repeatingLinearGradient: DSP[String] = gradientStyle("repeating-linear-gradient")

  /** @see https://developer.mozilla.org/en-US/docs/Web/CSS/gradient/radial-gradient */
  lazy val radialGradient: DSP[String] = gradientStyle("radial-gradient")

  /** @see https://developer.mozilla.org/en-US/docs/Web/CSS/gradient/repeating-radial-gradient */
  lazy val repeatingRadialGradient: DSP[String] = gradientStyle("repeating-radial-gradient")

  /** @see https://developer.mozilla.org/en-US/docs/Web/CSS/gradient/conic-gradient */
  lazy val conicGradient: DSP[String] = gradientStyle("conic-gradient")

  /** @see https://developer.mozilla.org/en-US/docs/Web/CSS/gradient/repeating-conic-gradient */
  lazy val repeatingConicGradient: DSP[String] = gradientStyle("repeating-conic-gradient")

  // Gradient args are plain CSS syntax, like calc's, so they share its validator.
  private def gradientStyle(fnName: String): DSP[String] =
    derivedStyle(args => s"$fnName(${encodeCalcValue(args)})")
}
