package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.DerivedStyleBuilder

/** Grid line positions, e.g. for `gridColumn` and `gridRowStart`. */
trait GridLine[DSP[_]] { this: DerivedStyleBuilder[DSP] =>

  /** Span the provided number of grid tracks, e.g. `gridColumn.span := 2`
    * sets `grid-column: span 2`.
    *
    * For named lines, set the whole value, e.g. `gridColumn := "span name"`.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/grid-column-start
    */
  lazy val span: DSP[Int] = derivedStyle(n => s"span ${n}")
}
