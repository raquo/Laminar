package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait AnimationDirection extends Normal[String] { this: StyleProp[String] =>

  /** Each cycle plays backwards, from the last keyframe to the first. */
  lazy val reverse: StyleSetter[String, String] = this := "reverse"

  /** Cycles alternate direction, starting forwards. */
  lazy val alternate: StyleSetter[String, String] = this := "alternate"

  /** Cycles alternate direction, starting backwards. */
  lazy val alternateReverse: StyleSetter[String, String] = this := "alternate-reverse"

}
