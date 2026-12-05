package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait TransformStyle { this: StyleProp[String] =>

  /** Children are flattened into the plane of the element. */
  lazy val flat: StyleSetter[String, String] = this := "flat"

  /** Children are positioned in the 3D space shared with the element. */
  lazy val preserve3d: StyleSetter[String, String] = this := "preserve-3d"

}
