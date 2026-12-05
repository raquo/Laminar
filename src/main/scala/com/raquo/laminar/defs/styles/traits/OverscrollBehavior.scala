package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait OverscrollBehavior extends Auto[String] with None[String] { this: StyleProp[String] =>

  /**
    * Scrolling past the boundary does not propagate to ancestor scroll
    * containers (no scroll chaining), but local effects like the bounce
    * effect are kept. `none` also prevents those local effects.
    */
  lazy val contain: StyleSetter[String, String] = this := "contain"

}
