package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.DerivedStyleBuilder

/** Each of these accepts the comma-separated arguments of the corresponding CSS function,
  * e.g. `backgroundImage.linearGradient := "to right, red, blue 30%"`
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

  // Gradient args never need quotes, backslashes or semicolons (url() is not allowed
  // inside gradients), so calc's sanitizer fits them too.
  private def gradientStyle(fnName: String): DSP[String] =
    derivedStyle(args => s"$fnName(${encodeCalcValue(args)})")
}
