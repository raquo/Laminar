package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait CaptionSide { this: StyleProp[String] =>

  /** The caption is placed above the table. */
  lazy val top: StyleSetter[String, String] = this := "top"

  /** The caption is placed below the table. */
  lazy val bottom: StyleSetter[String, String] = this := "bottom"

}
