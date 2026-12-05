package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.StyleBuilder

/** @see https://developer.mozilla.org/en-US/docs/Web/CSS/easing-function */
trait TimingFunction[SSS] { this: StyleBuilder[SSS] =>

  /** @param x1 0..1, x of the first control point
    * @param y1 y of the first control point. Values outside 0..1 overshoot.
    * @param x2 0..1, x of the second control point
    * @param y2 y of the second control point. Values outside 0..1 overshoot.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/easing-function/cubic-bezier
    */
  def cubicBezier(x1: Double, y1: Double, x2: Double, y2: Double): SSS =
    styleSetter(s"cubic-bezier($x1, $y1, $x2, $y2)")

  /** Splits the transition into `count` equal steps, jumping at the end of each step.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/easing-function/steps
    */
  def steps(count: Int): SSS =
    styleSetter(s"steps($count)")
}
