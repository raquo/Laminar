package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait TimingFunction { this: StyleProp[String] =>

  /**
    * Speeds up at the start, then slows down towards the end. Same as
    * `cubic-bezier(0.25, 0.1, 0.25, 1)`. This is the default.
    */
  lazy val ease: StyleSetter[String, String] = this := "ease"

  /** Constant speed. Same as `cubic-bezier(0, 0, 1, 1)`. */
  lazy val linear: StyleSetter[String, String] = this := "linear"

  /** Starts slowly, then speeds up. Same as `cubic-bezier(0.42, 0, 1, 1)`. */
  lazy val easeIn: StyleSetter[String, String] = this := "ease-in"

  /** Starts quickly, then slows down. Same as `cubic-bezier(0, 0, 0.58, 1)`. */
  lazy val easeOut: StyleSetter[String, String] = this := "ease-out"

  /**
    * Starts slowly, speeds up, then slows down. Same as
    * `cubic-bezier(0.42, 0, 0.58, 1)`.
    */
  lazy val easeInOut: StyleSetter[String, String] = this := "ease-in-out"

  /** Jumps to the end state immediately. Same as `steps(1, jump-start)`. */
  lazy val stepStart: StyleSetter[String, String] = this := "step-start"

  /** Stays in the start state until the end. Same as `steps(1, jump-end)`. */
  lazy val stepEnd: StyleSetter[String, String] = this := "step-end"

}
