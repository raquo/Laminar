package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.DerivedStyleBuilder

import scala.scalajs.js.|

/** Grid track sizes, e.g. for `gridAutoRows`. See also [[GridTrackList]]. */
trait GridTrack[DSP[_]] extends Length[DSP] { this: DerivedStyleBuilder[DSP] =>

  /** A share of the grid container's free space, e.g. `1fr`. Only valid in track sizes.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/flex_value
    */
  lazy val fr: DSP[Int | Double] = derivedStyle(n => s"${n}fr")

  /** A track size between the provided min and max, e.g. `"100px, 1fr"`.
    * Arguments are validated like [[calc]]'s.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/minmax
    */
  lazy val minmax: DSP[String] = derivedStyle(args => s"minmax(${encodeCalcValue(args)})")

  /** A track sized to its content, but no larger than the provided size, e.g. `"300px"`.
    * The argument is validated like [[calc]]'s.
    *
    * This is the `fit-content()` function. On props like `width`, `fitContent` is the
    * `fit-content` keyword instead, which takes no argument.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/fit-content_function
    */
  lazy val fitContent: DSP[String] = derivedStyle(arg => s"fit-content(${encodeCalcValue(arg)})")
}
