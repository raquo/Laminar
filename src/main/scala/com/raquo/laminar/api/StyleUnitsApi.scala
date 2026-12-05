package com.raquo.laminar.api

import com.raquo.laminar.api.StyleUnitsApi.StyleEncoder
import com.raquo.laminar.defs.styles.units
import com.raquo.laminar.keys.{DerivedStyleBuilder, StyleBuilder}

trait StyleUnitsApi
extends StyleBuilder[String]
with DerivedStyleBuilder[StyleEncoder]
with units.GlobalUnits[StyleEncoder]
with units.Color[String]
with units.Length[StyleEncoder]
with units.GridTrackList[StyleEncoder]
with units.GridLine[StyleEncoder]
with units.Time[StyleEncoder]
with units.Angle[StyleEncoder]
with units.TimingFunction[String]
with units.Url[StyleEncoder]
with units.Gradient[StyleEncoder] {

  override protected def styleSetter(value: String): String = value

  override protected def derivedStyle[A](encode: A => String): StyleEncoder[A] = new StyleEncoder[A] {
    override def apply(v: A): String = encode(v)
  }
}

object StyleUnitsApi {

  /** This marker trait is used for implicit conversions. For all intents and purposes it's just a function. */
  trait StyleEncoder[-A] extends Function1[A, String]
}
