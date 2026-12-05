package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait TextDecorationStyle { this: StyleProp[String] =>

  /** Draws a single line. */
  lazy val solid: StyleSetter[String, String] = this := "solid"

  /** Draws a double line. */
  lazy val double: StyleSetter[String, String] = this := "double"

  /** Draws a dotted line. */
  lazy val dotted: StyleSetter[String, String] = this := "dotted"

  /** Draws a dashed line. */
  lazy val dashed: StyleSetter[String, String] = this := "dashed"

  /** Draws a wavy line. */
  lazy val wavy: StyleSetter[String, String] = this := "wavy"

}
