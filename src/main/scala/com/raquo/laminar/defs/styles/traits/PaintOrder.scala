package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait PaintOrder extends Normal[String] { this: StyleProp[String] =>

  /** Paint fill first, then the other parts in their default order. */
  lazy val fill: StyleSetter[String, String] = this := "fill"

  /**
    * Paint stroke first, then the other parts in their default order.
    * E.g. to draw a text outline behind the text's fill.
    */
  lazy val stroke: StyleSetter[String, String] = this := "stroke"

  /** Paint markers first, then the other parts in their default order. */
  lazy val markers: StyleSetter[String, String] = this := "markers"

}
