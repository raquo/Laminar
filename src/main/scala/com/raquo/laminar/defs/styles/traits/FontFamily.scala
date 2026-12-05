package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait FontFamily { this: StyleProp[String] =>

  lazy val serif: StyleSetter[String, String] = this := "serif"

  lazy val sansSerif: StyleSetter[String, String] = this := "sans-serif"

  lazy val monospace: StyleSetter[String, String] = this := "monospace"

  lazy val cursive: StyleSetter[String, String] = this := "cursive"

  lazy val fantasy: StyleSetter[String, String] = this := "fantasy"

  /** The default UI font of the operating system. */
  lazy val systemUi: StyleSetter[String, String] = this := "system-ui"

  /** The default serif UI font of the operating system. */
  lazy val uiSerif: StyleSetter[String, String] = this := "ui-serif"

  /** The default sans-serif UI font of the operating system. */
  lazy val uiSansSerif: StyleSetter[String, String] = this := "ui-sans-serif"

  /** The default monospace UI font of the operating system. */
  lazy val uiMonospace: StyleSetter[String, String] = this := "ui-monospace"

  /** The default rounded UI font of the operating system. */
  lazy val uiRounded: StyleSetter[String, String] = this := "ui-rounded"

  /** Font for mathematical expressions. */
  lazy val math: StyleSetter[String, String] = this := "math"

  /** Font for emoji characters. */
  lazy val emoji: StyleSetter[String, String] = this := "emoji"

  /** Chinese Fang Song typeface, between serif and cursive. */
  lazy val fangsong: StyleSetter[String, String] = this := "fangsong"

}
