package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait TextDecorationThickness extends Auto[String] with LineWidth { this: StyleProp[String] =>

  /** Use the thickness preferred by the font file, or auto if it has none. */
  lazy val fromFont: StyleSetter[String, String] = this := "from-font"

}
