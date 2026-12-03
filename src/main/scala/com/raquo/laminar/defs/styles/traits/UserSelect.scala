package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait UserSelect extends None[String] with Auto[String] { this: StyleProp[String] =>

  /**
    * The text of the element and its sub-elements is not selectable. Note that
    * the Selection object can still contain these elements.
    */
  override lazy val none: StyleSetter[String, String] = this := "none"

  /**
    * The used value of auto is determined as follows:
    * - On the ::before and ::after pseudo elements, the used value is none
    * - Otherwise, if the used value of user-select on the parent of this
    *   element is all, the used value is all
    * - Otherwise, if the used value of user-select on the parent of this
    *   element is none, the used value is none
    * - Otherwise, the used value is text
    */
  override lazy val auto: StyleSetter[String, String] = this := "auto"

  /** The text can be selected by the user. */
  lazy val text: StyleSetter[String, String] = this := "text"

  /**
    * The content of the element shall be selected atomically: If a selection
    * would contain part of the element, then the selection must contain the
    * entire element including all its descendants. If a double-click or
    * context-click occurred in sub-elements, the highest ancestor with this
    * value will be selected.
    */
  lazy val all: StyleSetter[String, String] = this := "all"

}
