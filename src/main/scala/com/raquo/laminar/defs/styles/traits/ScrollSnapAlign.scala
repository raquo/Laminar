package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait ScrollSnapAlign extends None[String] { this: StyleProp[String] =>

  /** Snap the start of this box to the start of the scroll container's snapport. */
  lazy val start: StyleSetter[String, String] = this := "start"

  /** Snap the end of this box to the end of the scroll container's snapport. */
  lazy val end: StyleSetter[String, String] = this := "end"

  /** Snap the center of this box to the center of the scroll container's snapport. */
  lazy val center: StyleSetter[String, String] = this := "center"

}
