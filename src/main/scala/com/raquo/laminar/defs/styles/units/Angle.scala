package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.DerivedStyleBuilder

import scala.scalajs.js.|

/** @see https://developer.mozilla.org/en-US/docs/Web/CSS/angle */
trait Angle[DSP[_]] extends Calc[DSP] { this: DerivedStyleBuilder[DSP] =>

  /** Degrees. A full circle is 360deg. */
  lazy val deg: DSP[Int | Double] = derivedStyle(n => s"${n}deg")

  /** Turns. A full circle is 1turn. */
  lazy val turn: DSP[Int | Double] = derivedStyle(n => s"${n}turn")

  /** Radians. A full circle is 2π rad. */
  lazy val rad: DSP[Int | Double] = derivedStyle(n => s"${n}rad")

  /** Gradians. A full circle is 400grad. */
  lazy val grad: DSP[Int | Double] = derivedStyle(n => s"${n}grad")
}
