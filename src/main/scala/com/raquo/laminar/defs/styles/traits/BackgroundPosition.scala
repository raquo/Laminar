package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait BackgroundPosition { this: StyleProp[String] =>

  /** Aligns to the left edge. Center vertically, unless another keyword is given. */
  lazy val left: StyleSetter[String, String] = this := "left"

  /** Aligns to the center, horizontally and vertically, unless another keyword is given. */
  lazy val center: StyleSetter[String, String] = this := "center"

  /** Aligns to the right edge. Center vertically, unless another keyword is given. */
  lazy val right: StyleSetter[String, String] = this := "right"

  /** Aligns to the top edge. Center horizontally, unless another keyword is given. */
  lazy val top: StyleSetter[String, String] = this := "top"

  /** Aligns to the bottom edge. Center horizontally, unless another keyword is given. */
  lazy val bottom: StyleSetter[String, String] = this := "bottom"

}
