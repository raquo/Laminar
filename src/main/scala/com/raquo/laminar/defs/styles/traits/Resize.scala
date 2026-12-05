package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait Resize extends None[String] { this: StyleProp[String] =>

  /** Resizable horizontally and vertically. */
  lazy val both: StyleSetter[String, String] = this := "both"

  /** Resizable horizontally only. */
  lazy val horizontal: StyleSetter[String, String] = this := "horizontal"

  /** Resizable vertically only. */
  lazy val vertical: StyleSetter[String, String] = this := "vertical"

  /** Resizable in the block direction (vertically in horizontal writing modes). */
  lazy val block: StyleSetter[String, String] = this := "block"

  /** Resizable in the inline direction (horizontally in horizontal writing modes). */
  lazy val inline: StyleSetter[String, String] = this := "inline"

}
