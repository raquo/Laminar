package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait ScrollSnapType extends None[String] { this: StyleProp[String] =>

  /** Snap to snap points on the horizontal axis, if the scroll ends close to one. */
  lazy val x: StyleSetter[String, String] = this := "x"

  /** Snap to snap points on the vertical axis, if the scroll ends close to one. */
  lazy val y: StyleSetter[String, String] = this := "y"

  /** Snap to snap points on the block axis, if the scroll ends close to one. */
  lazy val block: StyleSetter[String, String] = this := "block"

  /** Snap to snap points on the inline axis, if the scroll ends close to one. */
  lazy val inline: StyleSetter[String, String] = this := "inline"

  /** Snap to snap points on both axes, if the scroll ends close to one. */
  lazy val both: StyleSetter[String, String] = this := "both"

  /** Always snap to a snap point on the horizontal axis when the scroll ends. */
  lazy val xMandatory: StyleSetter[String, String] = this := "x mandatory"

  /** Always snap to a snap point on the vertical axis when the scroll ends. */
  lazy val yMandatory: StyleSetter[String, String] = this := "y mandatory"

  /** Always snap to a snap point on the block axis when the scroll ends. */
  lazy val blockMandatory: StyleSetter[String, String] = this := "block mandatory"

  /** Always snap to a snap point on the inline axis when the scroll ends. */
  lazy val inlineMandatory: StyleSetter[String, String] = this := "inline mandatory"

  /** Always snap to a snap point on both axes when the scroll ends. */
  lazy val bothMandatory: StyleSetter[String, String] = this := "both mandatory"

}
