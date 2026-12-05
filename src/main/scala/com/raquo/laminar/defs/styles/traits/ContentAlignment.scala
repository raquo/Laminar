package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait ContentAlignment extends Normal[String] { this: StyleProp[String] =>

  lazy val flexStart: StyleSetter[String, String] = this := "flex-start"

  lazy val flexEnd: StyleSetter[String, String] = this := "flex-end"

  lazy val center: StyleSetter[String, String] = this := "center"

  lazy val start: StyleSetter[String, String] = this := "start"

  lazy val end: StyleSetter[String, String] = this := "end"

  lazy val stretch: StyleSetter[String, String] = this := "stretch"

  lazy val spaceBetween: StyleSetter[String, String] = this := "space-between"

  lazy val spaceAround: StyleSetter[String, String] = this := "space-around"

  lazy val spaceEvenly: StyleSetter[String, String] = this := "space-evenly"

}
