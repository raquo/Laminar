package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait ScrollSnapStop extends Normal[String] { this: StyleProp[String] =>

  /** Do not scroll past this element's snap position, even with a fast swipe. */
  lazy val always: StyleSetter[String, String] = this := "always"

}
