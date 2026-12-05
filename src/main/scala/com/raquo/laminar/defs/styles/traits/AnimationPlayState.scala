package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait AnimationPlayState { this: StyleProp[String] =>

  /** The animation is playing. */
  lazy val running: StyleSetter[String, String] = this := "running"

  /** The animation is paused. */
  lazy val paused: StyleSetter[String, String] = this := "paused"

}
