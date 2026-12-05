package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait AnimationFillMode extends None[String] { this: StyleProp[String] =>

  /** After the animation ends, the element keeps the styles of the last keyframe. */
  lazy val forwards: StyleSetter[String, String] = this := "forwards"

  /**
    * During the delay before the animation starts, the element already has
    * the styles of the first keyframe.
    */
  lazy val backwards: StyleSetter[String, String] = this := "backwards"

  /** Applies both `forwards` and `backwards`. */
  lazy val both: StyleSetter[String, String] = this := "both"

}
