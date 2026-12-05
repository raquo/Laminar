package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait AlignContent extends ContentAlignment { this: StyleProp[String] =>

  lazy val baseline: StyleSetter[String, String] = this := "baseline"

  lazy val firstBaseline: StyleSetter[String, String] = this := "first baseline"

}
