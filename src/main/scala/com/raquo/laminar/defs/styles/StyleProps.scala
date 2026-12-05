package com.raquo.laminar.defs.styles

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.keys.DerivedStyleProp
import com.raquo.laminar.defs.styles.{traits => s}
import com.raquo.laminar.defs.styles.{units => u}
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

import scala.scalajs.js.|

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait StyleProps {


  protected type DSP[V] = DerivedStyleProp[V]

  protected type SSS = StyleSetter[String, String]


  /**
    * Create custom CSS property
    *
    * @param name - name of CSS property, e.g. "font-weight"
    *
    * @tparam V   - type of values recognized by JS for this property, e.g. Int
    *               Note: String is always allowed regardless of the type you put here.
    *               If unsure, use String type as V.
    */
  def styleProp[V](name: String): StyleProp[V] = new StyleProp(name)


  // -- Basic types --

  protected def doubleStyle(key: String): StyleProp[Double | String] =
    new StyleProp[Double | String](key)

  protected def intStyle(key: String): StyleProp[Int | String] =
    new StyleProp[Int | String](key)

  protected def stringStyle(key: String): StyleProp[String] =
    new StyleProp[String](key)


  // -- Shared types --

  protected def alignContentStyle(key: String): StyleProp[String] with s.AlignContent =
    new StyleProp[String](key) with s.AlignContent

  protected def autoStyle[V](key: String): StyleProp[V] with s.Auto[V] =
    new StyleProp[V](key) with s.Auto[V]

  protected def backgroundPositionStyle(key: String): StyleProp[String] with s.BackgroundPosition =
    new StyleProp[String](key) with s.BackgroundPosition

  protected def backgroundRepeatStyle(key: String): StyleProp[String] with s.BackgroundRepeat =
    new StyleProp[String](key) with s.BackgroundRepeat

  protected def backgroundSizeStyle(key: String): StyleProp[String] with s.BackgroundSize =
    new StyleProp[String](key) with s.BackgroundSize

  protected def borderLineStyle(key: String): StyleProp[String] with s.BorderLine =
    new StyleProp[String](key) with s.BorderLine

  protected def colorAutoStyle(key: String): StyleProp[String] with s.Color with s.Auto[String] with u.Color[SSS] =
    new StyleProp[String](key) with s.Color with s.Auto[String] with u.Color[SSS]

  protected def colorStyle(key: String): StyleProp[String] with s.Color with u.Color[SSS] =
    new StyleProp[String](key) with s.Color with u.Color[SSS]

  protected def flexPositionAutoStyle(key: String): StyleProp[String] with s.FlexPosition with s.Auto[String] =
    new StyleProp[String](key) with s.FlexPosition with s.Auto[String]

  protected def flexPositionStyle(key: String): StyleProp[String] with s.FlexPosition =
    new StyleProp[String](key) with s.FlexPosition

  protected def gridLineStyle(key: String): StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] =
    new StyleProp[Int | String](key) with s.Auto[Int | String] with u.GridLine[DSP]

  protected def gridTemplateStyle(key: String): StyleProp[String] with s.GridTemplate =
    new StyleProp[String](key) with s.GridTemplate

  protected def gridTrackSizeStyle(key: String): StyleProp[String] with s.GridTrackSize =
    new StyleProp[String](key) with s.GridTrackSize

  protected def imageNoneStyle(key: String): StyleProp[String] with s.None[String] with u.Url[DSP] with u.Gradient[DSP] =
    new StyleProp[String](key) with s.None[String] with u.Url[DSP] with u.Gradient[DSP]

  protected def lengthAutoStyle(key: String): StyleProp[String] with s.Auto[String] with u.Length[DSP] =
    new StyleProp[String](key) with s.Auto[String] with u.Length[DSP]

  protected def lengthNormalStyle(key: String): StyleProp[String] with s.Normal[String] with u.Length[DSP] =
    new StyleProp[String](key) with s.Normal[String] with u.Length[DSP]

  protected def lengthStyle(key: String): StyleProp[String] with u.Length[DSP] =
    new StyleProp[String](key) with u.Length[DSP]

  protected def lineWidthStyle(key: String): StyleProp[String] with s.LineWidth =
    new StyleProp[String](key) with s.LineWidth

  protected def minMaxLengthAutoStyle(key: String): StyleProp[String] with s.MinMaxLength with s.Auto[String] =
    new StyleProp[String](key) with s.MinMaxLength with s.Auto[String]

  protected def minMaxLengthNoneStyle(key: String): StyleProp[String] with s.MinMaxLength with s.None[String] =
    new StyleProp[String](key) with s.MinMaxLength with s.None[String]

  protected def noneStyle[V](key: String): StyleProp[V] with s.None[V] =
    new StyleProp[V](key) with s.None[V]

  protected def overflowStyle(key: String): StyleProp[String] with s.Overflow =
    new StyleProp[String](key) with s.Overflow

  protected def overscrollBehaviorStyle(key: String): StyleProp[String] with s.OverscrollBehavior =
    new StyleProp[String](key) with s.OverscrollBehavior

  protected def paddingBoxSizingStyle(key: String): StyleProp[String] with s.PaddingBoxSizing =
    new StyleProp[String](key) with s.PaddingBoxSizing

  protected def pageBreakStyle(key: String): StyleProp[String] with s.PageBreak =
    new StyleProp[String](key) with s.PageBreak

  protected def textAlignStyle(key: String): StyleProp[String] with s.TextAlign =
    new StyleProp[String](key) with s.TextAlign

  protected def textDecorationLineStyle(key: String): StyleProp[String] with s.TextDecoration =
    new StyleProp[String](key) with s.TextDecoration

  protected def timeStyle(key: String): StyleProp[String] with u.Time[DSP] =
    new StyleProp[String](key) with u.Time[DSP]

  protected def timingFunctionStyle(key: String): StyleProp[String] with s.TimingFunction with u.TimingFunction[SSS] =
    new StyleProp[String](key) with s.TimingFunction with u.TimingFunction[SSS]


  // -- Unique types --

  protected def animationDirectionStyle(key: String): StyleProp[String] with s.AnimationDirection =
    new StyleProp[String](key) with s.AnimationDirection

  protected def animationFillModeStyle(key: String): StyleProp[String] with s.AnimationFillMode =
    new StyleProp[String](key) with s.AnimationFillMode

  protected def animationIterationCountStyle(key: String): StyleProp[Double | String] with s.AnimationIterationCount[Double | String] =
    new StyleProp[Double | String](key) with s.AnimationIterationCount[Double | String]

  protected def animationPlayStateStyle(key: String): StyleProp[String] with s.AnimationPlayState =
    new StyleProp[String](key) with s.AnimationPlayState

  protected def backfaceVisibilityStyle(key: String): StyleProp[String] with s.BackfaceVisibility =
    new StyleProp[String](key) with s.BackfaceVisibility

  protected def backgroundAttachmentStyle(key: String): StyleProp[String] with s.BackgroundAttachment =
    new StyleProp[String](key) with s.BackgroundAttachment

  protected def borderCollapseStyle(key: String): StyleProp[String] with s.BorderCollapse =
    new StyleProp[String](key) with s.BorderCollapse

  protected def boxSizingStyle(key: String): StyleProp[String] with s.BoxSizing =
    new StyleProp[String](key) with s.BoxSizing

  protected def captionSideStyle(key: String): StyleProp[String] with s.CaptionSide =
    new StyleProp[String](key) with s.CaptionSide

  protected def clearStyle(key: String): StyleProp[String] with s.Clear =
    new StyleProp[String](key) with s.Clear

  protected def colorImageNoneStyle(key: String): StyleProp[String] with s.Color with s.None[String] with u.Color[SSS] with u.Url[DSP] with u.Gradient[DSP] =
    new StyleProp[String](key) with s.Color with s.None[String] with u.Color[SSS] with u.Url[DSP] with u.Gradient[DSP]

  protected def colorUrlNoneStyle(key: String): StyleProp[String] with s.Color with s.None[String] with u.Color[SSS] with u.Url[DSP] =
    new StyleProp[String](key) with s.Color with s.None[String] with u.Color[SSS] with u.Url[DSP]

  protected def columnFillStyle(key: String): StyleProp[String] with s.ColumnFill =
    new StyleProp[String](key) with s.ColumnFill

  protected def columnSpanStyle(key: String): StyleProp[Int | String] with s.ColumnSpan[Int | String] =
    new StyleProp[Int | String](key) with s.ColumnSpan[Int | String]

  protected def cursorStyle(key: String): StyleProp[String] with s.Cursor =
    new StyleProp[String](key) with s.Cursor

  protected def directionStyle(key: String): StyleProp[String] with s.Direction =
    new StyleProp[String](key) with s.Direction

  protected def displayStyle(key: String): StyleProp[String] with s.Display =
    new StyleProp[String](key) with s.Display

  protected def emptyCellsStyle(key: String): StyleProp[String] with s.EmptyCells =
    new StyleProp[String](key) with s.EmptyCells

  protected def flexDirectionStyle(key: String): StyleProp[String] with s.FlexDirection =
    new StyleProp[String](key) with s.FlexDirection

  protected def flexWrapStyle(key: String): StyleProp[String] with s.FlexWrap =
    new StyleProp[String](key) with s.FlexWrap

  protected def floatStyle(key: String): StyleProp[String] with s.Float =
    new StyleProp[String](key) with s.Float

  protected def fontFamilyStyle(key: String): StyleProp[String] with s.FontFamily =
    new StyleProp[String](key) with s.FontFamily

  protected def fontFeatureSettings(key: String): StyleProp[String] with s.FontFeatureSettings =
    new StyleProp[String](key) with s.FontFeatureSettings

  protected def fontSizeStyle(key: String): StyleProp[String] with s.FontSize =
    new StyleProp[String](key) with s.FontSize

  protected def fontStyleStyle(key: String): StyleProp[String] with s.FontStyle =
    new StyleProp[String](key) with s.FontStyle

  protected def fontWeightStyle(key: String): StyleProp[Int | String] with s.FontWeight[Int | String] =
    new StyleProp[Int | String](key) with s.FontWeight[Int | String]

  protected def gridAutoFlowStyle(key: String): StyleProp[String] with s.GridAutoFlow =
    new StyleProp[String](key) with s.GridAutoFlow

  protected def isolationStyle(key: String): StyleProp[String] with s.Isolation =
    new StyleProp[String](key) with s.Isolation

  protected def justifyContentStyle(key: String): StyleProp[String] with s.JustifyContent =
    new StyleProp[String](key) with s.JustifyContent

  protected def justifyItemsStyle(key: String): StyleProp[String] with s.JustifyItems =
    new StyleProp[String](key) with s.JustifyItems

  protected def justifySelfAutoStyle(key: String): StyleProp[String] with s.JustifySelf with s.Auto[String] =
    new StyleProp[String](key) with s.JustifySelf with s.Auto[String]

  protected def lengthNoneStyle(key: String): StyleProp[String] with s.None[String] with u.Length[DSP] =
    new StyleProp[String](key) with s.None[String] with u.Length[DSP]

  protected def lineAutoStyle(key: String): StyleProp[String] with s.Line with s.Auto[String] =
    new StyleProp[String](key) with s.Line with s.Auto[String]

  protected def lineHeightStyle(key: String): StyleProp[Double | String] with s.Normal[Double | String] with u.Length[DSP] =
    new StyleProp[Double | String](key) with s.Normal[Double | String] with u.Length[DSP]

  protected def listStylePositionStyle(key: String): StyleProp[String] with s.ListStylePosition =
    new StyleProp[String](key) with s.ListStylePosition

  protected def listStyleTypeStyle(key: String): StyleProp[String] with s.ListStyleType =
    new StyleProp[String](key) with s.ListStyleType

  protected def mixBlendModeStyle(key: String): StyleProp[String] with s.MixBlendMode =
    new StyleProp[String](key) with s.MixBlendMode

  protected def objectFitStyle(key: String): StyleProp[String] with s.ObjectFit =
    new StyleProp[String](key) with s.ObjectFit

  protected def overflowWrapStyle(key: String): StyleProp[String] with s.OverflowWrap =
    new StyleProp[String](key) with s.OverflowWrap

  protected def paintOrderStyle(key: String): StyleProp[String] with s.PaintOrder =
    new StyleProp[String](key) with s.PaintOrder

  protected def pointerEventsStyle(key: String): StyleProp[String] with s.PointerEvents =
    new StyleProp[String](key) with s.PointerEvents

  protected def positionStyle(key: String): StyleProp[String] with s.Position =
    new StyleProp[String](key) with s.Position

  protected def resizeStyle(key: String): StyleProp[String] with s.Resize =
    new StyleProp[String](key) with s.Resize

  protected def scrollBehaviorStyle(key: String): StyleProp[String] with s.ScrollBehavior =
    new StyleProp[String](key) with s.ScrollBehavior

  protected def scrollSnapAlignStyle(key: String): StyleProp[String] with s.ScrollSnapAlign =
    new StyleProp[String](key) with s.ScrollSnapAlign

  protected def scrollSnapStopStyle(key: String): StyleProp[String] with s.ScrollSnapStop =
    new StyleProp[String](key) with s.ScrollSnapStop

  protected def scrollSnapTypeStyle(key: String): StyleProp[String] with s.ScrollSnapType =
    new StyleProp[String](key) with s.ScrollSnapType

  protected def scrollbarGutterStyle(key: String): StyleProp[String] with s.ScrollbarGutter =
    new StyleProp[String](key) with s.ScrollbarGutter

  protected def scrollbarWidthStyle(key: String): StyleProp[String] with s.ScrollbarWidth =
    new StyleProp[String](key) with s.ScrollbarWidth

  protected def tableLayoutStyle(key: String): StyleProp[String] with s.TableLayout =
    new StyleProp[String](key) with s.TableLayout

  protected def textDecorationStyleStyle(key: String): StyleProp[String] with s.TextDecorationStyle =
    new StyleProp[String](key) with s.TextDecorationStyle

  protected def textDecorationThicknessStyle(key: String): StyleProp[String] with s.TextDecorationThickness =
    new StyleProp[String](key) with s.TextDecorationThickness

  protected def textOverflowStyle(key: String): StyleProp[String] with s.TextOverflow =
    new StyleProp[String](key) with s.TextOverflow

  protected def textTransformStyle(key: String): StyleProp[String] with s.TextTransform =
    new StyleProp[String](key) with s.TextTransform

  protected def textUnderlinePositionStyle(key: String): StyleProp[String] with s.TextUnderlinePosition =
    new StyleProp[String](key) with s.TextUnderlinePosition

  protected def transformStyleStyle(key: String): StyleProp[String] with s.TransformStyle =
    new StyleProp[String](key) with s.TransformStyle

  protected def urlNoneStyle(key: String): StyleProp[String] with s.None[String] with s.Normal[String] with u.Url[DSP] =
    new StyleProp[String](key) with s.None[String] with s.Normal[String] with u.Url[DSP]

  protected def userSelectStyle(key: String): StyleProp[String] with s.UserSelect =
    new StyleProp[String](key) with s.UserSelect

  protected def verticalAlignStyle(key: String): StyleProp[String] with s.VerticalAlign =
    new StyleProp[String](key) with s.VerticalAlign

  protected def visibilityStyle(key: String): StyleProp[String] with s.Visibility =
    new StyleProp[String](key) with s.Visibility

  protected def whiteSpaceStyle(key: String): StyleProp[String] with s.WhiteSpace =
    new StyleProp[String](key) with s.WhiteSpace

  protected def wordBreakStyle(key: String): StyleProp[String] with s.WordBreak =
    new StyleProp[String](key) with s.WordBreak



  // -- Style Props --


  /**
    * The accent-color CSS property sets the accent color for user-interface
    * controls generated by some elements, such as checkboxes, radio buttons,
    * range inputs and progress bars.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/accent-color accent-color @ MDN]]
    */
  lazy val accentColor: StyleProp[String] with s.Color with s.Auto[String] with u.Color[SSS] = colorAutoStyle("accent-color")


  /**
    * The all shorthand CSS property resets all of an element's properties except
    * unicode-bidi, direction, and CSS Custom Properties. It can set properties to
    * their initial or inherited values, or to the values specified in another
    * stylesheet origin.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/all all @ MDN]]
    */
  lazy val all: StyleProp[String] = stringStyle("all")


  /**
    * The animation CSS property is a shorthand property for animation-name,
    * animation-duration, animation-timing-function, animation-delay,
    * animation-iteration-count and animation-direction.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation animation @ MDN]]
    */
  lazy val animation: StyleProp[String] = stringStyle("animation")


  /**
    * The animation-delay CSS property specifies when the animation should start.
    * This lets the animation sequence begin some time after it's applied to an
    * element.
    *
    * A value of 0s, which is the default value of the property, indicates that
    * the animation should begin as soon as it's applied. Otherwise, the value
    * specifies an offset from the moment the animation is applied to the element;
    * animation will begin that amount of time after being applied.
    *
    * Specifying a negative value for the animation delay causes the animation to
    * begin executing immediately. However, it will appear to have begun executing
    * partway through its cycle. For example, if you specify -1s as the animation
    * delay time, the animation will begin immediately but will start 1 second
    * into the animation sequence.
    *
    * If you specify a negative value for the animation delay, but the starting
    * value is implicit, the starting value is taken from the moment the animation
    * is applied to the element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-delay animation-delay @ MDN]]
    */
  lazy val animationDelay: StyleProp[String] with u.Time[DSP] = timeStyle("animation-delay")


  /**
    * The animation-direction CSS property indicates whether the animation should
    * play in reverse on alternate cycles.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-direction animation-direction @ MDN]]
    */
  lazy val animationDirection: StyleProp[String] with s.AnimationDirection = animationDirectionStyle("animation-direction")


  /**
    * The animation-duration CSS property specifies the Length of time that an
    * animation should take to complete one cycle.
    *
    * A value of 0s, which is the default value, indicates that no animation should
    * occur.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-duration animation-duration @ MDN]]
    */
  lazy val animationDuration: StyleProp[String] with u.Time[DSP] = timeStyle("animation-duration")


  /**
    * The animation-fill-mode CSS property specifies how a CSS animation should
    * apply styles to its target before and after it is executing.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-fill-mode animation-fill-mode @ MDN]]
    */
  lazy val animationFillMode: StyleProp[String] with s.AnimationFillMode = animationFillModeStyle("animation-fill-mode")


  /**
    * The animation-iteration-count CSS property defines the number of times an
    * animation cycle should be played before stopping.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-iteration-count animation-iteration-count @ MDN]]
    */
  lazy val animationIterationCount: StyleProp[Double | String] with s.AnimationIterationCount[Double | String] = animationIterationCountStyle("animation-iteration-count")


  /**
    * The animation-name CSS property specifies a list of animations that should
    * be applied to the selected element. Each name indicates a @keyframes at-rule
    * that defines the property values for the animation sequence.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-name animation-name @ MDN]]
    */
  lazy val animationName: StyleProp[String] = stringStyle("animation-name")


  /**
    * The animation-play-state CSS property determines whether an animation is
    * running or paused. You can query this property's value to determine whether
    * or not the animation is currently running; in addition, you can set its
    * value to pause and resume playback of an animation.
    *
    * Resuming a paused animation will start the animation from where it left off
    * at the time it was paused, rather than starting over from the beginning of
    * the animation sequence.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-play-state animation-play-state @ MDN]]
    */
  lazy val animationPlayState: StyleProp[String] with s.AnimationPlayState = animationPlayStateStyle("animation-play-state")


  /**
    * The CSS animation-timing-function property specifies how a CSS animation
    * should progress over the duration of each cycle. The possible values are
    * one or several `<timing-function>`.
    *
    * For keyframed animations, the timing function applies between keyframes
    * rather than over the entire animation. In other words, the timing function
    * is applied at the start of the keyframe and at the end of the keyframe.
    *
    * An animation timing function defined within a keyframe block applies to that
    * keyframe. If no timing function is specified for the keyframe,
    * the timing function specified for the overall animation is used.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/animation-timing-function animation-timing-function @ MDN]]
    */
  lazy val animationTimingFunction: StyleProp[String] with s.TimingFunction with u.TimingFunction[SSS] = timingFunctionStyle("animation-timing-function")


  /**
    * The CSS align-content property sets the distribution of space between and
    * around content items along a flexbox's cross-axis or a grid's block axis.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/align-content align-content @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val alignContent: StyleProp[String] with s.AlignContent = alignContentStyle("align-content")


  /**
    * The CSS align-items property sets the align-self value on all direct children
    * as a group. In Flexbox, it controls the alignment of items on the Cross Axis.
    * In Grid Layout, it controls the alignment of items on the Block Axis within
    * their grid area.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/align-items align-items @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val alignItems: StyleProp[String] with s.FlexPosition = flexPositionStyle("align-items")


  /**
    * The align-self CSS property overrides a grid or flex item's align-items
    * value. In Grid, it aligns the item inside the grid area. In Flexbox,
    * it aligns the item on the cross axis.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/align-self align-self @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val alignSelf: StyleProp[String] with s.FlexPosition with s.Auto[String] = flexPositionAutoStyle("align-self")


  /**
    * The aspect-ratio CSS property sets a preferred aspect ratio for the box,
    * which will be used in the calculation of auto sizes and some other layout
    * functions.
    *
    * Accepts a number like 1.5, or a string like "16 / 9" or "auto 16 / 9"
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/aspect-ratio aspect-ratio @ MDN]]
    */
  lazy val aspectRatio: StyleProp[Double | String] with s.Auto[Double | String] = autoStyle("aspect-ratio")


  /**
    * The backdrop-filter CSS property lets you apply graphical effects such as
    * blurring or color shifting to the area behind an element. Because it applies
    * to everything behind the element, to see the effect the element or its
    * background needs to be transparent or partially transparent.
    *
    * Value: none, or a space-separated list of filter functions,
    * e.g. "blur(4px) brightness(60%)".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/backdrop-filter backdrop-filter @ MDN]]
    */
  lazy val backdropFilter: StyleProp[String] with s.None[String] = noneStyle("backdrop-filter")


  /**
    * The background CSS property is a shorthand for setting the individual
    * background values in a single place in the style sheet. background can be
    * used to set the values for one or more of: background-clip, background-color,
    * background-image, background-origin, background-position, background-repeat,
    * background-size, and background-attachment.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background background @ MDN]]
    */
  lazy val background: StyleProp[String] with s.Color with s.None[String] with u.Color[SSS] with u.Url[DSP] with u.Gradient[DSP] = colorImageNoneStyle("background")


  /**
    * If a background-image is specified, the background-attachment CSS
    * property determines whether that image's position is fixed within
    * the viewport, or scrolls along with its containing block.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-attachment background-attachment @ MDN]]
    */
  lazy val backgroundAttachment: StyleProp[String] with s.BackgroundAttachment = backgroundAttachmentStyle("background-attachment")


  /**
    * The background-clip CSS property specifies whether an element's background,
    * either the color or image, extends underneath its border.
    *
    * If there is no background image, this property has only visual effect when
    * the border has transparent regions (because of border-style) or partially
    * opaque regions; otherwise the border covers up the difference.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-clip background-clip @ MDN]]
    */
  lazy val backgroundClip: StyleProp[String] with s.PaddingBoxSizing = paddingBoxSizingStyle("background-clip")


  /**
    * The background-color CSS property sets the background color of an element,
    * either through a color value or the keyword transparent.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-color background-color @ MDN]]
    */
  lazy val backgroundColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("background-color")


  /**
    * The background-image CSS property sets one or more background images on an
    * element. The background images are drawn on stacking context layers on top
    * of each other. The first layer specified is drawn as if it is closest to
    * the user. The borders of the element are then drawn on top of them, and the
    * background-color is drawn beneath them.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-image background-image @ MDN]]
    */
  lazy val backgroundImage: StyleProp[String] with s.None[String] with u.Url[DSP] with u.Gradient[DSP] = imageNoneStyle("background-image")


  /**
    * The background-origin CSS property determines the background positioning
    * area, that is the position of the origin of an image specified using the
    * background-image CSS property.
    *
    * Note that background-origin is ignored when background-attachment is fixed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-origin background-origin @ MDN]]
    */
  lazy val backgroundOrigin: StyleProp[String] with s.PaddingBoxSizing = paddingBoxSizingStyle("background-origin")


  /**
    * The background-position CSS property sets the initial position, relative to
    * the background position layer defined by background-origin for each defined
    * background image.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-position background-position @ MDN]]
    */
  lazy val backgroundPosition: StyleProp[String] with s.BackgroundPosition = backgroundPositionStyle("background-position")


  /**
    * The background-repeat CSS property defines how background images are repeated.
    * A background image can be repeated along the horizontal axis, the vertical
    * axis, both, or not repeated at all. When the repetition of the image tiles
    * doesn't let them exactly cover the background, the way adjustments are done
    * can be controlled by the author: by default, the last image is clipped, but
    * the different tiles can instead be re-sized, or space can be inserted
    * between the tiles.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-repeat background-repeat @ MDN]]
    */
  lazy val backgroundRepeat: StyleProp[String] with s.BackgroundRepeat = backgroundRepeatStyle("background-repeat")


  /**
    * The background-size CSS property specifies the size of the background
    * images. The size of the image can be fully constrained or only partially in
    * order to preserve its intrinsic ratio.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/background-size background-size @ MDN]]
    */
  lazy val backgroundSize: StyleProp[String] with s.BackgroundSize = backgroundSizeStyle("background-size")


  /**
    * The CSS backface-visibility property determines whether or not the back
    * face of the element is visible when facing the user. The back face of an
    * element always is a transparent background, letting, when visible, a mirror
    * image of the front face be displayed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/backface-visibility backface-visibility @ MDN]]
    */
  lazy val backfaceVisibility: StyleProp[String] with s.BackfaceVisibility = backfaceVisibilityStyle("backface-visibility")


  /**
    * The border CSS property is a shorthand property for setting the individual
    * border property values in a single place in the style sheet. border can be
    * used to set the values for one or more of: border-width, border-style,
    * border-color.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border border @ MDN]]
    */
  lazy val border: StyleProp[String] with s.None[String] = noneStyle("border")


  /**
    * The border-top CSS property is a shorthand that sets the values of
    * border-top-color, border-top-style, and border-top-width. These
    * properties describe the top border of elements.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-top border-top @ MDN]]
    */
  lazy val borderTop: StyleProp[String] with s.None[String] = noneStyle("border-top")


  /**
    * The border-right CSS property is a shorthand that sets the values of
    * border-right-color, border-right-style, and border-right-width. These
    * properties describe the right border of elements.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-right border-right @ MDN]]
    */
  lazy val borderRight: StyleProp[String] with s.None[String] = noneStyle("border-right")


  /**
    * The border-bottom CSS property is a shorthand that sets the values of
    * border-bottom-color, border-bottom-style, and border-bottom-width. These
    * properties describe the bottom border of elements.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-bottom border-bottom @ MDN]]
    */
  lazy val borderBottom: StyleProp[String] with s.None[String] = noneStyle("border-bottom")


  /**
    * The border-left CSS property is a shorthand that sets the values of
    * border-left-color, border-left-style, and border-left-width. These
    * properties describe the left border of elements.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-left border-left @ MDN]]
    */
  lazy val borderLeft: StyleProp[String] with s.None[String] = noneStyle("border-left")


  /**
    * The border-color CSS property is a shorthand for setting the color of the
    * four sides of an element's border: border-top-color, border-right-color,
    * border-bottom-color, border-left-color.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-color border-color @ MDN]]
    */
  lazy val borderColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("border-color")


  /**
    * The border-top-color CSS property sets the color of the top border of an element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-top-color border-top-color @ MDN]]
    */
  lazy val borderTopColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("border-top-color")


  /**
    * The border-right-color CSS property sets the color of the right border of an element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-right-color border-right-color @ MDN]]
    */
  lazy val borderRightColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("border-right-color")


  /**
    * The border-bottom-color CSS property sets the color of the bottom border of an element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-bottom-color border-bottom-color @ MDN]]
    */
  lazy val borderBottomColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("border-bottom-color")


  /**
    * The border-left-color CSS property sets the color of the left border of an element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-left-color border-left-color @ MDN]]
    */
  lazy val borderLeftColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("border-left-color")


  /**
    * The border-image CSS property draws an image around a given element.
    * It replaces the element's regular border.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-image border-image @ MDN]]
    */
  lazy val borderImage: StyleProp[String] with s.None[String] with u.Url[DSP] with u.Gradient[DSP] = imageNoneStyle("border-image")


  /**
    * The border-style CSS property is a shorthand property for setting the line
    * style for all four sides of the element's border.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-style border-style @ MDN]]
    */
  lazy val borderStyle: StyleProp[String] with s.BorderLine = borderLineStyle("border-style")


  /**
    * The border-top-style CSS property sets the line style of the top border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-top-style border-top-style @ MDN]]
    */
  lazy val borderTopStyle: StyleProp[String] with s.BorderLine = borderLineStyle("border-top-style")


  /**
    * The border-right-style CSS property sets the line style of the right border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-right-style border-right-style @ MDN]]
    */
  lazy val borderRightStyle: StyleProp[String] with s.BorderLine = borderLineStyle("border-right-style")


  /**
    * The border-bottom-style CSS property sets the line style of the bottom border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-bottom-style border-bottom-style @ MDN]]
    */
  lazy val borderBottomStyle: StyleProp[String] with s.BorderLine = borderLineStyle("border-bottom-style")


  /**
    * The border-left-style CSS property sets the line style of the left border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-left-style border-left-style @ MDN]]
    */
  lazy val borderLeftStyle: StyleProp[String] with s.BorderLine = borderLineStyle("border-left-style")


  /**
    * The border-width CSS property is a shorthand property for setting the width
    * for all four sides of the element's border.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-width border-width @ MDN]]
    */
  lazy val borderWidth: StyleProp[String] with s.LineWidth = lineWidthStyle("border-width")


  /**
    * The border-top-width CSS property sets the line width of the top border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-top-width border-top-width @ MDN]]
    */
  lazy val borderTopWidth: StyleProp[String] with s.LineWidth = lineWidthStyle("border-top-width")


  /**
    * The border-right-width CSS property sets the line width of the right border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-right-width border-right-width @ MDN]]
    */
  lazy val borderRightWidth: StyleProp[String] with s.LineWidth = lineWidthStyle("border-right-width")


  /**
    * The border-bottom-width CSS property sets the line width of the bottom border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-bottom-width border-bottom-width @ MDN]]
    */
  lazy val borderBottomWidth: StyleProp[String] with s.LineWidth = lineWidthStyle("border-bottom-width")


  /**
    * The border-left-width CSS property sets the line width of the left border of a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-left-width border-left-width @ MDN]]
    */
  lazy val borderLeftWidth: StyleProp[String] with s.LineWidth = lineWidthStyle("border-left-width")


  /**
    * The border-radius CSS property allows Web authors to define how rounded
    * border corners are. The curve of each corner is defined using one or two
    * radii, defining its shape: circle or ellipse.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-radius border-radius @ MDN]]
    */
  lazy val borderRadius: StyleProp[String] with u.Length[DSP] = lengthStyle("border-radius")


  /**
    * The border-top-left-radius CSS property sets the rounding of the
    * top-left corner of the element. The rounding can be a circle or an
    * ellipse, or if one of the value is 0 no rounding is done and the corner is
    * square.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-top-left-radius border-top-left-radius @ MDN]]
    */
  lazy val borderTopLeftRadius: StyleProp[String] with u.Length[DSP] = lengthStyle("border-top-left-radius")


  /**
    * The border-top-right-radius CSS property sets the rounding of the top-right
    * corner of the element. The rounding can be a circle or an ellipse, or if
    * one of the value is 0 no rounding is done and the corner is square.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-top-right-radius border-top-right-radius @ MDN]]
    */
  lazy val borderTopRightRadius: StyleProp[String] with u.Length[DSP] = lengthStyle("border-top-right-radius")


  /**
    * The border-bottom-right-radius CSS property sets the rounding of the
    * bottom-right corner of the element. The rounding can be a circle or an
    * ellipse, or if one of the value is 0 no rounding is done and the corner is
    * square.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-bottom-right-radius border-bottom-right-radius @ MDN]]
    */
  lazy val borderBottomRightRadius: StyleProp[String] with u.Length[DSP] = lengthStyle("border-bottom-right-radius")


  /**
    * The border-bottom-left-radius CSS property sets the rounding of the
    * bottom-left corner of the element. The rounding can be a circle or an
    * ellipse, or if one of the value is 0 no rounding is done and the corner is
    * square.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-bottom-left-radius border-bottom-left-radius @ MDN]]
    */
  lazy val borderBottomLeftRadius: StyleProp[String] with u.Length[DSP] = lengthStyle("border-bottom-left-radius")


  /**
    * The border-collapse CSS property selects a table's border model. This has
    * a big influence on the look and style of the table cells.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-collapse border-collapse @ MDN]]
    */
  lazy val borderCollapse: StyleProp[String] with s.BorderCollapse = borderCollapseStyle("border-collapse")


  /**
    * The border-spacing CSS property specifies the distance between the borders
    * of adjacent cells (only for the separated borders model). This is equivalent
    * to the cellspacing attribute in presentational HTML, but an optional second
    * value can be used to set different horizontal and vertical spacing.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/border-spacing border-spacing @ MDN]]
    */
  lazy val borderSpacing: StyleProp[String] with u.Length[DSP] = lengthStyle("border-spacing")


  /**
    * The bottom CSS property participates in specifying the position of
    * positioned elements.
    *
    * For absolutely positioned elements, that is those with position: absolute
    * or position: fixed, it specifies the distance between the bottom margin edge
    * of the element and the bottom edge of its containing block.
    *
    * For relatively positioned elements, that is those with position: relative,
    * it specifies the distance the element is moved above its normal position.
    *
    * However, the top property overrides the bottom property, so if top is not
    * auto, the computed value of bottom is the negative of the computed value of
    * top.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/bottom bottom @ MDN]]
    */
  lazy val bottom: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("bottom")


  /**
    * The box-shadow CSS property describes one or more shadow effects as a
    * comma-separated list. It allows casting a drop shadow from the frame of
    * almost any element. If a border-radius is specified on the element with a
    * box shadow, the box shadow takes on the same rounded corners. The z-ordering
    * of multiple box shadows is the same as multiple text shadows (the first
    * specified shadow is on top).
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/box-shadow box-shadow @ MDN]]
    */
  lazy val boxShadow: StyleProp[String] with s.None[String] = noneStyle("box-shadow")


  /**
    * The box-sizing CSS property is used to alter the default CSS box model used
    * to calculate widths and heights of elements. It is possible to use this
    * property to emulate the behavior of browsers that do not correctly support
    * the CSS box model specification.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/box-sizing box-sizing @ MDN]]
    */
  lazy val boxSizing: StyleProp[String] with s.BoxSizing = boxSizingStyle("box-sizing")


  /**
    * The caption-side CSS property positions the content of a table's caption
    * on the specified side (top or bottom).
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/caption-side caption-side @ MDN]]
    */
  lazy val captionSide: StyleProp[String] with s.CaptionSide = captionSideStyle("caption-side")


  /**
    * The caret-color CSS property sets the color of the insertion caret, the
    * visible marker where the next character typed will be inserted.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/caret-color caret-color @ MDN]]
    */
  lazy val caretColor: StyleProp[String] with s.Color with s.Auto[String] with u.Color[SSS] = colorAutoStyle("caret-color")


  /**
    * The clear CSS property specifies whether an element can be next to floating
    * elements that precede it or must be moved down (cleared) below them.
    *
    * The clear property applies to both floating and non-floating elements.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/clear clear @ MDN]]
    */
  lazy val clear: StyleProp[String] with s.Clear = clearStyle("clear")


  /**
    * The clip CSS property defines what portion of an element is visible. The
    * clip property applies only to elements with position:absolute.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/clip clip @ MDN]]
    */
  lazy val clip: StyleProp[String] = stringStyle("clip")


  /**
    * The CSS color property sets the foreground color of an element's text
    * content, and its decorations. It doesn't affect any other characteristic of
    * the element; it should really be called text-color and would have been
    * named so, save for historical reasons.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/color color @ MDN]]
    */
  lazy val color: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("color")


  /**
    * The columns CSS property is a shorthand property allowing to set both the
    * column-width and the column-count properties at the same time.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/columns columns @ MDN]]
    */
  lazy val columns: StyleProp[String] = stringStyle("columns")


  /**
    * The column-count CSS property describes the number of columns of the element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-count column-count @ MDN]]
    */
  lazy val columnCount: StyleProp[Int | String] with s.Auto[Int | String] = autoStyle("column-count")


  /**
    * The column-fill CSS property controls how contents are partitioned into
    * columns. Contents are either balanced, which means that contents in all
    * columns will have the same height or, when using auto, just take up the
    * room the content needs.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-fill column-fill @ MDN]]
    */
  lazy val columnFill: StyleProp[String] with s.ColumnFill = columnFillStyle("column-fill")


  /**
    * The column-gap CSS property sets the size of the gap (gutter) between an element's columns.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-gap column-gap @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/#aa-gap-row-gap-column-gap Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val columnGap: StyleProp[String] with s.Normal[String] with u.Length[DSP] = lengthNormalStyle("column-gap")


  /**
    * The column-span CSS property makes it possible for an element to span across
    * all columns when its value is set to `all`. An element that spans more than
    * one column is called a spanning element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-span column-span @ MDN]]
    */
  lazy val columnSpan: StyleProp[Int | String] with s.ColumnSpan[Int | String] = columnSpanStyle("column-span")


  /**
    * The column-width CSS property suggests an optimal column width. This is not
    * an absolute value but a mere hint. Browser will adjust the width of the
    * column around that suggested value, allowing to achieve scalable designs
    * that fit different screen sizes. The column-count CSS property has precedence
    * over column-width. To set an exact column width, all length values must be
    * specified. In horizontal text these are width, column-width, column-gap,
    * and column-rule-width.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-width column-width @ MDN]]
    */
  lazy val columnWidth: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("column-width")


  /**
    * In multi-column layouts, the column-rule CSS property specifies a straight
    * line, or "rule", to be drawn between each column. It is a convenient
    * shorthand to avoid setting each of the individual column-rule-* properties
    * separately : column-rule-width, column-rule-style and column-rule-color.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-rule column-rule @ MDN]]
    */
  lazy val columnRule: StyleProp[String] = stringStyle("column-rule")


  /**
    * The column-rule-color CSS property lets you set the color of the rule drawn
    * between columns in multi-column layouts.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-rule-color column-rule-color @ MDN]]
    */
  lazy val columnRuleColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("column-rule-color")


  /**
    * The column-rule-width CSS property lets you set the width of the rule drawn
    * between columns in multi-column layouts.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-rule-width column-rule-width @ MDN]]
    */
  lazy val columnRuleWidth: StyleProp[String] with s.LineWidth = lineWidthStyle("column-rule-width")


  /**
    * The column-rule-style CSS property lets you set the style of the rule drawn
    * between columns in multi-column layouts.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/column-rule-style column-rule-style @ MDN]]
    */
  lazy val columnRuleStyle: StyleProp[String] with s.BorderLine = borderLineStyle("column-rule-style")


  /**
    * The `content` CSS property is used with the ::before and ::after pseudo-elements
    * to generate content in an element. Objects inserted using the content
    * property are anonymous replaced elements.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/content content @ MDN]]
    */
  lazy val contentCss: StyleProp[String] with s.None[String] with s.Normal[String] with u.Url[DSP] = urlNoneStyle("content")


  /**
    * The counter-increment CSS property is used to increase the value of CSS
    * Counters by a given value. The counter's value can be reset using the
    * counter-reset CSS property.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/counter-increment counter-increment @ MDN]]
    */
  lazy val counterIncrement: StyleProp[String] = stringStyle("counter-increment")


  /**
    * The counter-reset CSS property is used to reset CSS Counters to a given
    * value.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/counter-reset counter-reset @ MDN]]
    */
  lazy val counterReset: StyleProp[String] = stringStyle("counter-reset")


  /**
    * The cursor CSS property specifies the mouse cursor displayed when the mouse
    * pointer is over an element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/cursor cursor @ MDN]]
    */
  lazy val cursor: StyleProp[String] with s.Cursor = cursorStyle("cursor")


  /**
    * Set the direction CSS property to match the direction of the text: rtl for
    * Hebrew or Arabic text and ltr for other scripts. This is typically done as
    * part of the document (e.g., using the dir attribute in HTML) rather than
    * through direct use of CSS.
    *
    * The property sets the base text direction of block-level elements and the
    * direction of embeddings created by the unicode-bidi property. It also sets
    * the default alignment of text and block-level elements and the direction
    * that cells flow within a table row.
    *
    * Unlike the dir attribute in HTML, the direction property is not inherited
    * from table columns into table cells, since CSS inheritance follows the
    * document tree, and table cells are inside of the rows but not inside of the
    * columns.
    *
    * The direction and unicode-bidi properties are the two only properties which
    * are not affected by the all shorthand.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/direction direction @ MDN]]
    */
  lazy val direction: StyleProp[String] with s.Direction = directionStyle("direction")


  /**
    * The display CSS property specifies the type of rendering box used for an
    * element. In HTML, default display property values are taken from behaviors
    * described in the HTML specifications or from the browser/user default
    * stylesheet. The default value in XML is inline.
    *
    * In addition to the many different display box types, the value none lets
    * you turn off the display of an element; when you use none, all descendant
    * elements also have their display turned off. The document is rendered as
    * though the element doesn't exist in the document tree.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/display display @ MDN]]
    */
  lazy val display: StyleProp[String] with s.Display = displayStyle("display")


  /**
    * The empty-cells CSS property specifies how user agents should render borders
    * and backgrounds around cells that have no visible content.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/empty-cells empty-cells @ MDN]]
    */
  lazy val emptyCells: StyleProp[String] with s.EmptyCells = emptyCellsStyle("empty-cells")


  /**
    * The fill CSS property defines how SVG text content and the interior canvas of
    * SVG shapes are filled or painted. If present, it overrides the element's fill
    * attribute. Typically, you specify a color value for the fill.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/Reference/Properties/fill fill @ MDN]]
    */
  lazy val fill: StyleProp[String] with s.Color with s.None[String] with u.Color[SSS] with u.Url[DSP] = colorUrlNoneStyle("fill")


  /**
    * The fill-opacity CSS property defines the opacity of the painting operation
    * (color, gradient, pattern, etc.) applied to SVG shapes or text content elements
    * to fill the element. The property defines the opacity of the element's fill only;
    * it does not affect the stroke. If present, it overrides the element's fill-opacity
    * attribute.
    *
    * Accepted values: numbers from 0 (transparent) to 1 (opaque)
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/Reference/Properties/fill-opacity fill-opacity @ MDN]]
    */
  lazy val fillOpacity: StyleProp[Double | String] = doubleStyle("fill-opacity")


  /**
    * The fill-rule CSS property defines the rule used to determine which parts of the
    * SVG shape's canvas are included inside a shape to be filled. If present, it
    * overrides the element's fill-rule attribute.
    *
    * Accepted values: nonzero, evenodd – see visuals in MDN docs.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/Reference/Properties/fill-rule fill-rule @ MDN]]
    */
  lazy val fillRule: StyleProp[String] = stringStyle("fill-rule")


  /**
    * The filter CSS property applies graphical effects like blur or color shift
    * to an element. Filters are commonly used to adjust the rendering of images,
    * backgrounds, and borders.
    *
    * Value: none, or a space-separated list of filter functions,
    * e.g. "blur(4px) grayscale(50%)".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/filter filter @ MDN]]
    */
  lazy val filterCss: StyleProp[String] with s.None[String] = noneStyle("filter")


  /**
    * The flex CSS property is a shorthand property specifying the ability of a
    * flex item to alter its dimensions to fill available space. Flex items can
    * be stretched to use available space proportional to their flex grow factor
    * or their flex shrink factor to prevent overflow.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/flex flex @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val flex: StyleProp[String] with s.None[String] = noneStyle("flex")


  /**
    * The CSS flex-basis property specifies the flex basis which is the initial
    * main size of a flex item. The property determines the size of the
    * content-box unless specified otherwise using box-sizing.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/flex-basis flex-basis @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val flexBasis: StyleProp[String] with s.MinMaxLength with s.Auto[String] = minMaxLengthAutoStyle("flex-basis")


  /**
    * The CSS flex-direction property specifies how flex items are placed in the
    * flex container defining the main axis and the direction (normal or reversed).
    *
    * Note that the value row and row-reverse are affected by the directionality
    * of the flex container. If its dir attribute is ltr, row represents the
    * horizontal axis oriented from the left to the right, and row-reverse from
    * the right to the left; if the dir attribute is rtl, row represents the axis
    * oriented from the right to the left, and row-reverse from the left to the
    * right.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/flex-direction flex-direction @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val flexDirection: StyleProp[String] with s.FlexDirection = flexDirectionStyle("flex-direction")


  /**
    * The CSS flex-grow property specifies the flex grow factor of a flex item.
    *
    * Default value is 0.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/flex-grow flex-grow @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val flexGrow: StyleProp[Double | String] = doubleStyle("flex-grow")


  /**
    * The CSS flex-shrink property specifies the flex shrink factor of a flex item.
    *
    * Default value is 1.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/flex-shrink flex-shrink @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val flexShrink: StyleProp[Double | String] = doubleStyle("flex-shrink")


  /**
    * The CSS flex-wrap property specifies whether the children are forced into
    * a single line or if the items can be flowed on multiple lines.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/flex-wrap flex-wrap @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val flexWrap: StyleProp[String] with s.FlexWrap = flexWrapStyle("flex-wrap")


  /**
    * The float CSS property specifies that an element should be taken from the
    * normal flow and placed along the left or right side of its container, where
    * text and inline elements will wrap around it. A floating element is one
    * where the computed value of float is not `none`.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/float float @ MDN]]
    */
  lazy val float: StyleProp[String] with s.Float = floatStyle("float")


  /**
    * The font CSS property is either a shorthand property for setting font-style,
    * font-variant, font-weight, font-size, line-height and font-family, or a way
    * to set the element's font to a system font, using specific keywords.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/font font @ MDN]]
    */
  lazy val font: StyleProp[String] = stringStyle("font")


  /**
    * The font-family CSS property allows for a prioritized list of font family
    * names and/or generic family names to be specified for the selected element.
    * Unlike most other CSS properties, values are separated by a comma to indicate
    * that they are alternatives. The browser will select the first font on the
    * list that is installed on the computer, or that can be downloaded using the
    * information provided by a @font-face at-rule.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/font-family font-family @ MDN]]
    */
  lazy val fontFamily: StyleProp[String] with s.FontFamily = fontFamilyStyle("font-family")


  /**
    * The font-feature-settings CSS property allows control over advanced
    * typographic features in OpenType fonts.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/font-feature-settings font-feature-settings @ MDN]]
    */
  lazy val fontFeatureSettings: StyleProp[String] with s.FontFeatureSettings = fontFeatureSettings("font-feature-settings")


  /**
    * The font-size CSS property specifies the size of the font – specifically
    * the desired height of glyphs from the font. Setting the font size may, in
    * turn, change the size of other items, since it is used to compute the value
    * of em and ex Length units.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/font-size font-size @ MDN]]
    */
  lazy val fontSize: StyleProp[String] with s.FontSize = fontSizeStyle("font-size")


  /**
    * The font-size-adjust CSS property sets the size of lower-case letters
    * relative to the current font size (which defines the size of upper-case
    * letters).
    *
    * This is useful since the legibility of fonts, especially at small sizes, is
    * determined more by the size of lowercase letters than by the size of capital
    * letters. This can cause problems when the first-choice font-family is
    * unavailable and its replacement has a significantly different aspect ratio
    * (the ratio of the size of lowercase letters to the size of the font).
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/font-size-adjust font-size-adjust @ MDN]]
    */
  lazy val fontSizeAdjust: StyleProp[Double | String] with s.None[Double | String] = noneStyle("font-size-adjust")


  /**
    * The font-style CSS property allows italic or oblique faces to be selected
    * within a font-family.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/font-style font-style @ MDN]]
    */
  lazy val fontStyle: StyleProp[String] with s.FontStyle = fontStyleStyle("font-style")


  /**
    * The font-weight CSS property specifies the weight or boldness of the font.
    * However, some fonts are not available in all weights; some are available
    * only on normal and bold.
    *
    * Numeric font weights for fonts that provide more than just normal and bold.
    * If the exact weight given is unavailable, then 600-900 use the closest
    * available darker weight (or, if there is none, the closest available
    * lighter weight), and 100-500 use the closest available lighter weight (or,
    * if there is none, the closest available darker weight). This means that for
    * fonts that provide only normal and bold, 100-500 are normal, and 600-900
    * are bold.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/font-weight font-weight @ MDN]]
    */
  lazy val fontWeight: StyleProp[Int | String] with s.FontWeight[Int | String] = fontWeightStyle("font-weight")


  /**
    * The gap CSS shorthand property sets the gaps (gutters) between rows and columns.
    * This property lets you set both `column-gap` and `row-gap` at the same time.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/gap gap @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/#aa-gap-row-gap-column-gap Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val gap: StyleProp[String] with s.Normal[String] with u.Length[DSP] = lengthNormalStyle("gap")


  /**
    * The grid CSS shorthand property sets all of the explicit and implicit grid
    * properties in one declaration: grid-template-rows, grid-template-columns,
    * grid-template-areas, grid-auto-rows, grid-auto-columns and grid-auto-flow.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid grid @ MDN]]
    */
  lazy val grid: StyleProp[String] with s.None[String] = noneStyle("grid")


  /**
    * The grid-area CSS shorthand property sets a grid item's position and size: either
    * the name of an area from grid-template-areas, e.g. "main", or up to four grid lines:
    * "row-start / column-start / row-end / column-end".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-area grid-area @ MDN]]
    */
  lazy val gridArea: StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] = gridLineStyle("grid-area")


  /**
    * The grid-auto-columns CSS property sets the size of implicitly created grid
    * columns, i.e. those not defined by grid-template-columns. Accepts one or more
    * track sizes, e.g. "100px" or "minmax(100px, auto)".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-auto-columns grid-auto-columns @ MDN]]
    */
  lazy val gridAutoColumns: StyleProp[String] with s.GridTrackSize = gridTrackSizeStyle("grid-auto-columns")


  /**
    * The grid-auto-flow CSS property sets how grid items that aren't explicitly placed
    * flow into the grid: row by row or column by column, and whether to fill earlier
    * holes in the grid with later items.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-auto-flow grid-auto-flow @ MDN]]
    */
  lazy val gridAutoFlow: StyleProp[String] with s.GridAutoFlow = gridAutoFlowStyle("grid-auto-flow")


  /**
    * The grid-auto-rows CSS property sets the size of implicitly created grid rows,
    * i.e. those not defined by grid-template-rows. Accepts one or more track sizes,
    * e.g. "100px" or "minmax(100px, auto)".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-auto-rows grid-auto-rows @ MDN]]
    */
  lazy val gridAutoRows: StyleProp[String] with s.GridTrackSize = gridTrackSizeStyle("grid-auto-rows")


  /**
    * The grid-column CSS shorthand property sets a grid item's start and end column
    * lines, e.g. 2, "1 / 3", "span 2", or "1 / -1" to span all columns.
    *
    * Shorthand for grid-column-start and grid-column-end.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-column grid-column @ MDN]]
    */
  lazy val gridColumn: StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] = gridLineStyle("grid-column")


  /**
    * The grid-column-end CSS property sets the column line where a grid item ends,
    * e.g. 3, -1 for the last line, or "span 2".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-column-end grid-column-end @ MDN]]
    */
  lazy val gridColumnEnd: StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] = gridLineStyle("grid-column-end")


  /**
    * The grid-column-start CSS property sets the column line where a grid item starts,
    * e.g. 2, -2 for the second to last line, or "span 2".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-column-start grid-column-start @ MDN]]
    */
  lazy val gridColumnStart: StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] = gridLineStyle("grid-column-start")


  /**
    * The grid-row CSS shorthand property sets a grid item's start and end row lines,
    * e.g. 2, "1 / 3", "span 2", or "1 / -1" to span all rows.
    *
    * Shorthand for grid-row-start and grid-row-end.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-row grid-row @ MDN]]
    */
  lazy val gridRow: StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] = gridLineStyle("grid-row")


  /**
    * The grid-row-end CSS property sets the row line where a grid item ends,
    * e.g. 3, -1 for the last line, or "span 2".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-row-end grid-row-end @ MDN]]
    */
  lazy val gridRowEnd: StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] = gridLineStyle("grid-row-end")


  /**
    * The grid-row-start CSS property sets the row line where a grid item starts,
    * e.g. 2, -2 for the second to last line, or "span 2".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-row-start grid-row-start @ MDN]]
    */
  lazy val gridRowStart: StyleProp[Int | String] with s.Auto[Int | String] with u.GridLine[DSP] = gridLineStyle("grid-row-start")


  /**
    * The grid-template CSS shorthand property sets grid-template-rows,
    * grid-template-columns and grid-template-areas, e.g. "auto 1fr / 200px 1fr"
    * for rows, then columns.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-template grid-template @ MDN]]
    */
  lazy val gridTemplate: StyleProp[String] with s.None[String] = noneStyle("grid-template")


  /**
    * The grid-template-areas CSS property names areas of the grid, so that grid items
    * can be placed into them with grid-area. The value is one quoted string per row,
    * with one name per column, e.g. `"head head" "nav main"`. `.` marks an empty
    * cell. In Scala, a multi-line string with one row per line is easiest to read.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-template-areas grid-template-areas @ MDN]]
    */
  lazy val gridTemplateAreas: StyleProp[String] with s.None[String] = noneStyle("grid-template-areas")


  /**
    * The grid-template-columns CSS property defines the columns of a grid, as a list
    * of track sizes, e.g. "200px 1fr" or "repeat(auto-fill, minmax(10rem, 1fr))".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-template-columns grid-template-columns @ MDN]]
    */
  lazy val gridTemplateColumns: StyleProp[String] with s.GridTemplate = gridTemplateStyle("grid-template-columns")


  /**
    * The grid-template-rows CSS property defines the rows of a grid, as a list of
    * track sizes, e.g. "auto 1fr auto" or "repeat(3, 100px)".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/grid-template-rows grid-template-rows @ MDN]]
    */
  lazy val gridTemplateRows: StyleProp[String] with s.GridTemplate = gridTemplateStyle("grid-template-rows")


  /**
    * The height CSS property specifies the height of the content area of an
    * element. The content area is inside the padding, border, and margin of the
    * element.
    *
    * The min-height and max-height properties override height.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/height height @ MDN]]
    */
  lazy val height: StyleProp[String] with s.MinMaxLength with s.Auto[String] = minMaxLengthAutoStyle("height")


  /**
    * The inset CSS property is a shorthand that corresponds to the top, right,
    * bottom, and/or left properties. It has the same multi-value syntax as the
    * margin shorthand.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/inset inset @ MDN]]
    */
  lazy val inset: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("inset")


  /**
    * The inset-block CSS property defines the logical block start and end offsets
    * of an element, which map to physical offsets depending on the element's
    * writing mode, directionality, and text orientation.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/inset-block inset-block @ MDN]]
    */
  lazy val insetBlock: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("inset-block")


  /**
    * The inset-block-start CSS property defines the logical block start offset
    * of an element. It corresponds to top in horizontal-tb writing mode.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/inset-block-start inset-block-start @ MDN]]
    */
  lazy val insetBlockStart: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("inset-block-start")


  /**
    * The inset-block-end CSS property defines the logical block end offset
    * of an element. It corresponds to bottom in horizontal-tb writing mode.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/inset-block-end inset-block-end @ MDN]]
    */
  lazy val insetBlockEnd: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("inset-block-end")


  /**
    * The inset-inline CSS property defines the logical inline start and end
    * offsets of an element, which map to physical offsets depending on the
    * element's writing mode, directionality, and text orientation.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/inset-inline inset-inline @ MDN]]
    */
  lazy val insetInline: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("inset-inline")


  /**
    * The inset-inline-start CSS property defines the logical inline start offset
    * of an element. It corresponds to left in horizontal-tb ltr writing mode.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/inset-inline-start inset-inline-start @ MDN]]
    */
  lazy val insetInlineStart: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("inset-inline-start")


  /**
    * The inset-inline-end CSS property defines the logical inline end offset
    * of an element. It corresponds to right in horizontal-tb ltr writing mode.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/inset-inline-end inset-inline-end @ MDN]]
    */
  lazy val insetInlineEnd: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("inset-inline-end")


  /**
    * This property determines whether an element must create a new stacking context.
    * It is especially helpful when used in conjunction with mix-blend-mode and z-index.
    *
    * Allowed values: "isolate", "auto"
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/isolation isolation @ MDN]]
    */
  lazy val isolation: StyleProp[String] with s.Isolation = isolationStyle("isolation")


  /**
    * The CSS justify-content property defines how a browser distributes available
    * space between and around elements when aligning flex items in the main-axis
    * of the current line. The alignment is done after the lengths and auto margins
    * are applied, meaning that, if there is at least one flexible element, with
    * flex-grow different than 0, it will have no effect as there won't be any
    * available space.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/justify-content justify-content @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val justifyContent: StyleProp[String] with s.JustifyContent = justifyContentStyle("justify-content")


  /**
    * The CSS justify-items property sets the default justify-self for all of the
    * element's items, aligning each item inside its alignment container, e.g. its
    * grid area, along the inline (row) axis. It has no effect in flex layout.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/justify-items justify-items @ MDN]]
    */
  lazy val justifyItems: StyleProp[String] with s.JustifyItems = justifyItemsStyle("justify-items")


  /**
    * The CSS justify-self property sets how an item is aligned inside its alignment
    * container, e.g. its grid area, along the inline (row) axis, overriding the
    * parent's justify-items. It has no effect on flex items.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/justify-self justify-self @ MDN]]
    */
  lazy val justifySelf: StyleProp[String] with s.JustifySelf with s.Auto[String] = justifySelfAutoStyle("justify-self")


  /**
    * The left CSS property specifies part of the position of positioned elements.
    *
    * For absolutely positioned elements (those with position: absolute or
    * position: fixed), it specifies the distance between the left margin edge of
    * the element and the left edge of its containing block.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/left left @ MDN]]
    */
  lazy val left: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("left")


  /**
    * The letter-spacing CSS property specifies spacing behavior between text
    * characters.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/letter-spacing letter-spacing @ MDN]]
    */
  lazy val letterSpacing: StyleProp[String] with s.Normal[String] with u.Length[DSP] = lengthNormalStyle("letter-spacing")


  /**
    * On block level elements, the line-height CSS property specifies the minimal
    * height of line boxes within the element.
    *
    * On non-replaced inline elements, line-height specifies the height that is
    * used in the calculation of the line box height.
    *
    * On replaced inline elements, like buttons or other input element,
    * line-height has no effect.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/line-height line-height @ MDN]]
    */
  lazy val lineHeight: StyleProp[Double | String] with s.Normal[Double | String] with u.Length[DSP] = lineHeightStyle("line-height")


  /**
    * The list-style CSS property is a shorthand property for setting
    * list-style-type, list-style-image and list-style-position.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/list-style list-style @ MDN]]
    */
  lazy val listStyle: StyleProp[String] with s.None[String] with u.Url[DSP] with u.Gradient[DSP] = imageNoneStyle("list-style")


  /**
    * The list-style-image CSS property sets the image that will be used as the
    * list item marker.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/list-style-image list-style-image @ MDN]]
    */
  lazy val listStyleImage: StyleProp[String] with s.None[String] with u.Url[DSP] with u.Gradient[DSP] = imageNoneStyle("list-style-image")


  /**
    * The list-style-position CSS property specifies the position of the marker
    * box in the principal block box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/list-style-position list-style-position @ MDN]]
    */
  lazy val listStylePosition: StyleProp[String] with s.ListStylePosition = listStylePositionStyle("list-style-position")


  /**
    * The list-style-type CSS property sets the marker (such as a disc, character,
    * or custom counter style) of a list item element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/list-style-type list-style-type @ MDN]]
    */
  lazy val listStyleType: StyleProp[String] with s.ListStyleType = listStyleTypeStyle("list-style-type")


  /**
    * The margin CSS property sets the margin for all four sides. It is a
    * shorthand to avoid setting each side separately with the other margin
    * properties: margin-top, margin-right, margin-bottom and margin-left.
    *
    * Negative values are also allowed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/margin margin @ MDN]]
    */
  lazy val margin: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("margin")


  /**
    * The margin-top CSS property of an element sets the margin space required on
    * the top of an element. A negative value is also allowed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/margin-top margin-top @ MDN]]
    */
  lazy val marginTop: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("margin-top")


  /**
    * The margin-right CSS property of an element sets the margin space required on
    * the right of an element. A negative value is also allowed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/margin-right margin-right @ MDN]]
    */
  lazy val marginRight: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("margin-right")


  /**
    * The margin-bottom CSS property of an element sets the margin space required on
    * the bottom of an element. A negative value is also allowed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/margin-bottom margin-bottom @ MDN]]
    */
  lazy val marginBottom: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("margin-bottom")


  /**
    * The margin-left CSS property of an element sets the margin space required on
    * the left of an element. A negative value is also allowed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/margin-left margin-left @ MDN]]
    */
  lazy val marginLeft: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("margin-left")


  /**
    * If the value is a URI value, the element pointed to by the URI is used as
    * an SVG mask.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/mask mask @ MDN]]
    */
  lazy val mask: StyleProp[String] with s.None[String] with u.Url[DSP] with u.Gradient[DSP] = imageNoneStyle("mask")


  /**
    * The mask-image CSS property sets the image that is used as mask layer for an
    * element. By default this means the alpha channel of the mask image will be
    * multiplied with the alpha channel of the element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/mask-image mask-image @ MDN]]
    */
  lazy val maskImage: StyleProp[String] with s.None[String] with u.Url[DSP] with u.Gradient[DSP] = imageNoneStyle("mask-image")


  /**
    * The mask-position CSS property sets the initial position, relative to the
    * mask position layer set by mask-origin, for each defined mask image.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/mask-position mask-position @ MDN]]
    */
  lazy val maskPosition: StyleProp[String] with s.BackgroundPosition = backgroundPositionStyle("mask-position")


  /**
    * The mask-repeat CSS property sets how mask images are repeated. A mask image
    * can be repeated along the horizontal axis, the vertical axis, both axes, or
    * not repeated at all.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/mask-repeat mask-repeat @ MDN]]
    */
  lazy val maskRepeat: StyleProp[String] with s.BackgroundRepeat = backgroundRepeatStyle("mask-repeat")


  /**
    * The mask-size CSS property specifies the sizes of the mask images. The size
    * of the image can be fully or partially constrained in order to preserve its
    * intrinsic ratio.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/mask-size mask-size @ MDN]]
    */
  lazy val maskSize: StyleProp[String] with s.BackgroundSize = backgroundSizeStyle("mask-size")


  /**
    * The max-height CSS property is used to set the maximum height of a given
    * element. It prevents the used value of the height property from becoming
    * larger than the value specified for max-height.
    *
    * max-height overrides height, but min-height overrides max-height.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/max-height max-height @ MDN]]
    */
  lazy val maxHeight: StyleProp[String] with s.MinMaxLength with s.None[String] = minMaxLengthNoneStyle("max-height")


  /**
    * The max-width CSS property is used to set the maximum width of a given
    * element. It prevents the used value of the width property from becoming
    * larger than the value specified for max-width.
    *
    * max-width overrides width, but min-width overrides max-width.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/max-width max-width @ MDN]]
    */
  lazy val maxWidth: StyleProp[String] with s.MinMaxLength with s.None[String] = minMaxLengthNoneStyle("max-width")


  /**
    * The min-height CSS property is used to set the minimum height of a given
    * element. It prevents the used value of the height property from becoming
    * smaller than the value specified for min-height.
    *
    * The value of min-height overrides both max-height and height.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/min-height min-height @ MDN]]
    */
  lazy val minHeight: StyleProp[String] with s.MinMaxLength with s.Auto[String] = minMaxLengthAutoStyle("min-height")


  /**
    * The min-width CSS property is used to set the minimum width of a given
    * element. It prevents the used value of the width property from becoming
    * smaller than the value specified for min-width.
    *
    * The value of min-width overrides both max-width and width.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/min-width min-width @ MDN]]
    */
  lazy val minWidth: StyleProp[String] with s.MinMaxLength with s.Auto[String] = minMaxLengthAutoStyle("min-width")


  /**
    * This property sets how an element's content should blend with
    * the content of the element's parent and the element's background.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/mix-blend-mode mix-blend-mode @ MDN]]
    */
  lazy val mixBlendMode: StyleProp[String] with s.MixBlendMode = mixBlendModeStyle("mix-blend-mode")


  /**
    * The object-fit CSS property sets how the content of a replaced element,
    * such as an <img> or <video>, should be resized to fit its container.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/object-fit object-fit @ MDN]]
    */
  lazy val objectFit: StyleProp[String] with s.ObjectFit = objectFitStyle("object-fit")


  /**
    * The object-position CSS property specifies the alignment of the selected
    * replaced element's contents within the element's box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/object-position object-position @ MDN]]
    */
  lazy val objectPosition: StyleProp[String] with s.BackgroundPosition = backgroundPositionStyle("object-position")


  /**
    * The opacity CSS property specifies the transparency of an element, that is,
    * the degree to which the background behind the element is overlaid.
    *
    * The value applies to the element as a whole, including its contents, even
    * though the value is not inherited by child elements. Thus, an element and
    * its contained children all have the same opacity relative to the element's
    * background, even if the element and its children have different opacities
    * relative to one another.
    *
    * Accepted values: numbers from 0 (transparent) to 1 (opaque)
    *
    * Using this property with a value different than 1 places the element in a
    * new stacking context.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/opacity opacity @ MDN]]
    */
  lazy val opacity: StyleProp[Double | String] = doubleStyle("opacity")


  /**
    * The order CSS property sets the order to lay out an item in a flex or grid
    * container. Items in a container are sorted by ascending order value and
    * then by their source code order. Items not given an explicit order value
    * are assigned the default value of 0.
    *
    * Note: it only affects visual order, not the order of keyboard navigation
    * or screen readers.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/order order @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/ Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val orderCss: StyleProp[Int | String] = intStyle("order")


  /**
    * The orphans CSS property refers to the minimum number of lines in a block
    * container that must be left at the bottom of the page. This property is
    * normally used to control how page breaks occur.
    *
    * Note: Firefox does not support this property
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/orphans orphans @ MDN]]
    */
  lazy val orphans: StyleProp[Int | String] = intStyle("orphans")


  /**
    * The CSS outline property is a shorthand property for setting one or more of
    * the individual outline properties outline-style, outline-width and
    * outline-color in a single rule. In most cases the use of this shortcut is
    * preferable and more convenient.
    *
    * Outlines do not take up space, they are drawn above the content.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/outline outline @ MDN]]
    */
  lazy val outline: StyleProp[String] with s.None[String] = noneStyle("outline")


  /**
    * The outline-style CSS property is used to set the style of the outline of
    * an element. An outline is a line that is drawn around elements, outside the
    * border edge, to make the element stand out.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/outline-style outline-style @ MDN]]
    */
  lazy val outlineStyle: StyleProp[String] with s.Line with s.Auto[String] = lineAutoStyle("outline-style")


  /**
    * The outline-width CSS property is used to set the width of the outline of
    * an element. An outline is a line that is drawn around elements, outside the
    * border edge, to make the element stand out.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/outline-width outline-width @ MDN]]
    */
  lazy val outlineWidth: StyleProp[String] with s.LineWidth = lineWidthStyle("outline-width")


  /**
    * The outline-color CSS property sets the color of the outline of an element.
    * An outline is a line that is drawn around elements, outside the border edge,
    * to make the element stand out.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/outline-color outline-color @ MDN]]
    */
  lazy val outlineColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("outline-color")


  /**
    * The outline-offset CSS property sets the amount of space between an outline
    * and the edge or border of an element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/outline-offset outline-offset @ MDN]]
    */
  lazy val outlineOffset: StyleProp[String] with u.Length[DSP] = lengthStyle("outline-offset")


  /**
    * The overflow CSS property specifies whether to clip content, render scroll
    * bars or display overflow content of a block-level element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/overflow overflow @ MDN]]
    */
  lazy val overflow: StyleProp[String] with s.Overflow = overflowStyle("overflow")


  /**
    * The overflow-x CSS property specifies whether to clip content, render a
    * scroll bar or display overflow content of a block-level element, when it
    * overflows at the left and right edges.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/overflow-x overflow-x @ MDN]]
    */
  lazy val overflowX: StyleProp[String] with s.Overflow = overflowStyle("overflow-x")


  /**
    * The overflow-y CSS property specifies whether to clip content, render a
    * scroll bar, or display overflow content of a block-level element, when it
    * overflows at the top and bottom edges.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/overflow-y overflow-y @ MDN]]
    */
  lazy val overflowY: StyleProp[String] with s.Overflow = overflowStyle("overflow-y")


  /**
    * The overflow-wrap CSS property specifies whether or not the browser should
    * insert line breaks within words to prevent text from overflowing its
    * content box.
    *
    * Aliases: [[wordWrap]]
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/overflow-wrap overflow-wrap @ MDN]]
    */
  lazy val overflowWrap: StyleProp[String] with s.OverflowWrap = overflowWrapStyle("overflow-wrap")


  lazy val wordWrap: StyleProp[String] with s.OverflowWrap = overflowWrap


  /**
    * The overscroll-behavior CSS property sets what a browser does when
    * reaching the boundary of a scrolling area, e.g. whether scrolling chains
    * to the parent page. Shorthand for overscroll-behavior-x and
    * overscroll-behavior-y.
    *
    * Note: in Safari, this has no effect on scroll containers that have no
    * scrollable overflow, so it can't reliably prevent scroll chaining from
    * e.g. modals whose content fits.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/overscroll-behavior overscroll-behavior @ MDN]]
    */
  lazy val overscrollBehavior: StyleProp[String] with s.OverscrollBehavior = overscrollBehaviorStyle("overscroll-behavior")


  /**
    * The overscroll-behavior-x CSS property sets what a browser does when reaching
    * the horizontal boundary of a scrolling area.
    *
    * Note: in Safari, this has no effect on scroll containers that have no
    * scrollable overflow, so it can't reliably prevent scroll chaining from
    * e.g. modals whose content fits.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/overscroll-behavior-x overscroll-behavior-x @ MDN]]
    */
  lazy val overscrollBehaviorX: StyleProp[String] with s.OverscrollBehavior = overscrollBehaviorStyle("overscroll-behavior-x")


  /**
    * The overscroll-behavior-y CSS property sets what a browser does when reaching
    * the vertical boundary of a scrolling area.
    *
    * Note: in Safari, this has no effect on scroll containers that have no
    * scrollable overflow, so it can't reliably prevent scroll chaining from
    * e.g. modals whose content fits.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/overscroll-behavior-y overscroll-behavior-y @ MDN]]
    */
  lazy val overscrollBehaviorY: StyleProp[String] with s.OverscrollBehavior = overscrollBehaviorStyle("overscroll-behavior-y")


  /**
    * The padding CSS property sets the required padding space on all sides of an
    * element. The padding area is the space between the content of the element
    * and its border. Negative values are not allowed.
    *
    * The padding property is a shorthand to avoid setting each side separately
    * (padding-top, padding-right, padding-bottom, padding-left).
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/padding padding @ MDN]]
    */
  lazy val padding: StyleProp[String] with u.Length[DSP] = lengthStyle("padding")


  /**
    * The padding-top CSS property of an element sets the padding space required
    * on the top of an element. The padding area is the space between the content
    * of the element and its border. Contrary to margin-top values, negative
    * values of padding-top are invalid.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/padding-top padding-top @ MDN]]
    */
  lazy val paddingTop: StyleProp[String] with u.Length[DSP] = lengthStyle("padding-top")


  /**
    * The padding-right CSS property of an element sets the padding space
    * required on the right side of an element. The padding area is the space
    * between the content of the element and its border. Negative values are not
    * allowed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/padding-right padding-right @ MDN]]
    */
  lazy val paddingRight: StyleProp[String] with u.Length[DSP] = lengthStyle("padding-right")


  /**
    * The padding-bottom CSS property of an element sets the height of the padding
    * area at the bottom of an element. The padding area is the space between the
    * content of the element and it's border. Contrary to margin-bottom values,
    * negative values of padding-bottom are invalid.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/padding-bottom padding-bottom @ MDN]]
    */
  lazy val paddingBottom: StyleProp[String] with u.Length[DSP] = lengthStyle("padding-bottom")


  /**
    * The padding-left CSS property of an element sets the padding space required
    * on the left side of an element. The padding area is the space between the
    * content of the element and it's border. A negative value is not allowed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/padding-left padding-left @ MDN]]
    */
  lazy val paddingLeft: StyleProp[String] with u.Length[DSP] = lengthStyle("padding-left")


  /**
    * The page-break-after CSS property adjusts page breaks after the current
    * element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/page-break-after page-break-after @ MDN]]
    */
  lazy val pageBreakAfter: StyleProp[String] with s.PageBreak = pageBreakStyle("page-break-after")


  /**
    * The page-break-before CSS property adjusts page breaks before the current
    * element.
    *
    * This properties applies to block elements that generate a box. It won't
    * apply on an empty div that won't generate a box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/page-break-before page-break-before @ MDN]]
    */
  lazy val pageBreakBefore: StyleProp[String] with s.PageBreak = pageBreakStyle("page-break-before")


  /**
    * The page-break-inside CSS property adjusts page breaks inside the current
    * element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/page-break-inside page-break-inside @ MDN]]
    */
  lazy val pageBreakInside: StyleProp[String] with s.PageBreak = pageBreakStyle("page-break-inside")


  /**
    * The paint-order CSS property sets the order in which the fill, stroke, and
    * markers of SVG shapes and text are painted. Also applies to HTML text,
    * e.g. to draw a -webkit-text-stroke outline behind the text.
    *
    * Accepts normal, or up to three of fill, stroke, markers, e.g. "stroke fill".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/paint-order paint-order @ MDN]]
    */
  lazy val paintOrder: StyleProp[String] with s.PaintOrder = paintOrderStyle("paint-order")


  /**
    * The perspective CSS property determines the distance between the z=0 plane
    * and the user in order to give to the 3D-positioned element some perspective.
    * Each 3D element with z>0 becomes larger; each 3D-element with z<0 becomes
    * smaller. The strength of the effect is determined by the value of this
    * property.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/perspective perspective @ MDN]]
    */
  lazy val perspective: StyleProp[String] with s.None[String] with u.Length[DSP] = lengthNoneStyle("perspective")


  /**
    * The perspective-origin CSS property determines the position the viewer is
    * looking at. It is used as the vanishing point by the perspective property.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/perspective-origin perspective-origin @ MDN]]
    */
  lazy val perspectiveOrigin: StyleProp[String] with s.BackgroundPosition = backgroundPositionStyle("perspective-origin")


  /**
    * The place-content CSS shorthand property sets align-content and justify-content.
    * One value sets both, two values are align-content, then justify-content,
    * e.g. "center space-between".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/place-content place-content @ MDN]]
    */
  lazy val placeContent: StyleProp[String] with s.AlignContent = alignContentStyle("place-content")


  /**
    * The place-items CSS shorthand property sets align-items and justify-items.
    * One value sets both, two values are align-items, then justify-items,
    * e.g. "center start".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/place-items place-items @ MDN]]
    */
  lazy val placeItems: StyleProp[String] with s.FlexPosition = flexPositionStyle("place-items")


  /**
    * The place-self CSS shorthand property sets align-self and justify-self.
    * One value sets both, two values are align-self, then justify-self,
    * e.g. "center start".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/place-self place-self @ MDN]]
    */
  lazy val placeSelf: StyleProp[String] with s.FlexPosition with s.Auto[String] = flexPositionAutoStyle("place-self")


  /**
    * The CSS property pointer-events allows authors to control under what
    * circumstances (if any) a particular graphic element can become the target
    * of mouse events. When this property is unspecified, the same characteristics
    * of the visiblePainted value apply to SVG content.
    *
    * In addition to indicating that the element is not the target of mouse events,
    * the value none instructs the mouse event to go "through" the element and
    * target whatever is "underneath" that element instead.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/pointer-events pointer-events @ MDN]]
    */
  lazy val pointerEvents: StyleProp[String] with s.PointerEvents = pointerEventsStyle("pointer-events")


  /**
    * The position CSS property chooses alternative rules for positioning elements,
    * designed to be useful for scripted animation effects.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/position position @ MDN]]
    */
  lazy val position: StyleProp[String] with s.Position = positionStyle("position")


  /**
    * The quotes CSS property sets how the browser should render quotation marks
    * that are added using the open-quotes or close-quotes values of the CSS
    * content property.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/quotes quotes @ MDN]]
    */
  lazy val quotesCss: StyleProp[String] = stringStyle("quotes")


  /**
    * The resize CSS property sets whether an element is resizable, and if so,
    * in which direction(s).
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/resize resize @ MDN]]
    */
  lazy val resize: StyleProp[String] with s.Resize = resizeStyle("resize")


  /**
    * The right CSS property specifies part of the position of positioned elements.
    *
    * For absolutely positioned elements (those with position: absolute or
    * position: fixed), it specifies the distance between the right margin edge
    * of the element and the right edge of its containing block.
    *
    * The right property has no effect on non-positioned elements.
    *
    * When both the right CSS property and the left CSS property are defined, the
    * position of the element is overspecified. In that case, the left value has
    * precedence when the container is left-to-right (that is that the right
    * computed value is set to -left), and the right value has precedence when
    * the container is right-to-left (that is that the left computed value is set
    * to -right).
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/right right @ MDN]]
    */
  lazy val right: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("right")


  /**
    * The row-gap CSS property sets the size of the gap (gutter) between an element's rows.
    *
    *  - [[https://developer.mozilla.org/en-US/docs/Web/CSS/row-gap row-gap @ MDN]]
    *  - [[https://css-tricks.com/snippets/css/a-guide-to-flexbox/#aa-gap-row-gap-column-gap Guide to Flexbox @ CSS-Tricks]]
    */
  lazy val rowGap: StyleProp[String] with s.Normal[String] with u.Length[DSP] = lengthNormalStyle("row-gap")


  /**
    * The scroll-behavior CSS property sets the behavior for a scrolling box
    * when scrolling is triggered by navigation or CSSOM scrolling APIs.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-behavior scroll-behavior @ MDN]]
    */
  lazy val scrollBehavior: StyleProp[String] with s.ScrollBehavior = scrollBehaviorStyle("scroll-behavior")


  /**
    * The scroll-margin CSS property is a shorthand that sets the scroll margin on all
    * sides at once.
    *
    * Scroll margin is an outset of the scroll snap area, used when snapping this
    * box into view, or scrolling it into view, e.g. with an anchor link.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-margin scroll-margin @ MDN]]
    */
  lazy val scrollMargin: StyleProp[String] with u.Length[DSP] = lengthStyle("scroll-margin")


  /**
    * The scroll-margin-top CSS property sets the scroll margin on the top
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-margin-top scroll-margin-top @ MDN]]
    */
  lazy val scrollMarginTop: StyleProp[String] with u.Length[DSP] = lengthStyle("scroll-margin-top")


  /**
    * The scroll-margin-right CSS property sets the scroll margin on the right
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-margin-right scroll-margin-right @ MDN]]
    */
  lazy val scrollMarginRight: StyleProp[String] with u.Length[DSP] = lengthStyle("scroll-margin-right")


  /**
    * The scroll-margin-bottom CSS property sets the scroll margin on the bottom
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-margin-bottom scroll-margin-bottom @ MDN]]
    */
  lazy val scrollMarginBottom: StyleProp[String] with u.Length[DSP] = lengthStyle("scroll-margin-bottom")


  /**
    * The scroll-margin-left CSS property sets the scroll margin on the left
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-margin-left scroll-margin-left @ MDN]]
    */
  lazy val scrollMarginLeft: StyleProp[String] with u.Length[DSP] = lengthStyle("scroll-margin-left")


  /**
    * The scroll-padding CSS property is a shorthand that sets the scroll padding on all
    * sides at once.
    *
    * Scroll padding is an inset of the scroll container's snapport, e.g. to keep
    * content from snapping or scrolling under a sticky header.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-padding scroll-padding @ MDN]]
    */
  lazy val scrollPadding: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("scroll-padding")


  /**
    * The scroll-padding-top CSS property sets the scroll padding on the top
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-padding-top scroll-padding-top @ MDN]]
    */
  lazy val scrollPaddingTop: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("scroll-padding-top")


  /**
    * The scroll-padding-right CSS property sets the scroll padding on the right
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-padding-right scroll-padding-right @ MDN]]
    */
  lazy val scrollPaddingRight: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("scroll-padding-right")


  /**
    * The scroll-padding-bottom CSS property sets the scroll padding on the bottom
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-padding-bottom scroll-padding-bottom @ MDN]]
    */
  lazy val scrollPaddingBottom: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("scroll-padding-bottom")


  /**
    * The scroll-padding-left CSS property sets the scroll padding on the left
    * side.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-padding-left scroll-padding-left @ MDN]]
    */
  lazy val scrollPaddingLeft: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("scroll-padding-left")


  /**
    * The scroll-snap-align CSS property specifies the box's snap position as an
    * alignment of its snap area within its snap container's snapport.
    *
    * Accepts one or two (block and inline axis) keywords, e.g. "start center".
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-snap-align scroll-snap-align @ MDN]]
    */
  lazy val scrollSnapAlign: StyleProp[String] with s.ScrollSnapAlign = scrollSnapAlignStyle("scroll-snap-align")


  /**
    * The scroll-snap-stop CSS property defines whether or not the scroll
    * container is allowed to "pass over" possible snap positions.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-snap-stop scroll-snap-stop @ MDN]]
    */
  lazy val scrollSnapStop: StyleProp[String] with s.ScrollSnapStop = scrollSnapStopStyle("scroll-snap-stop")


  /**
    * The scroll-snap-type CSS property is set on a scroll container, and sets
    * how strictly snap points are enforced, and on which axis.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scroll-snap-type scroll-snap-type @ MDN]]
    */
  lazy val scrollSnapType: StyleProp[String] with s.ScrollSnapType = scrollSnapTypeStyle("scroll-snap-type")


  /**
    * The scrollbar-gutter CSS property allows authors to reserve space for the
    * scrollbar, preventing unwanted layout changes as the content grows while
    * also avoiding unnecessary visuals when scrolling isn't needed.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scrollbar-gutter scrollbar-gutter @ MDN]]
    */
  lazy val scrollbarGutter: StyleProp[String] with s.ScrollbarGutter = scrollbarGutterStyle("scrollbar-gutter")


  /**
    * The scrollbar-width CSS property sets the maximum thickness of an element's
    * scrollbars when they are shown.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/scrollbar-width scrollbar-width @ MDN]]
    */
  lazy val scrollbarWidth: StyleProp[String] with s.ScrollbarWidth = scrollbarWidthStyle("scrollbar-width")


  /**
    * The table-layout CSS property sets the algorithm used to lay out `<table>`
    * cells, rows, and columns.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/table-layout table-layout @ MDN]]
    */
  lazy val tableLayout: StyleProp[String] with s.TableLayout = tableLayoutStyle("table-layout")


  /**
    * The text-align CSS property describes how inline content like text is
    * aligned in its parent block element. text-align does not control the
    * alignment of block elements itself, only their inline content.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-align text-align @ MDN]]
    */
  lazy val textAlign: StyleProp[String] with s.TextAlign = textAlignStyle("text-align")


  /**
    * The text-align-last CSS property describes how the last line of a block or
    * a line, right before a forced line break, is aligned.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-align-last text-align-last @ MDN]]
    */
  lazy val textAlignLast: StyleProp[String] with s.TextAlign = textAlignStyle("text-align-last")


  /**
    * The text-decoration CSS property is used to set the text formatting to
    * underline, overline, line-through or blink.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-decoration text-decoration @ MDN]]
    */
  lazy val textDecoration: StyleProp[String] with s.TextDecoration = textDecorationLineStyle("text-decoration")


  /**
    * The text-decoration-color CSS property sets the color of decorations added
    * to text by text-decoration-line.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-decoration-color text-decoration-color @ MDN]]
    */
  lazy val textDecorationColor: StyleProp[String] with s.Color with u.Color[SSS] = colorStyle("text-decoration-color")


  /**
    * The text-decoration-line CSS property sets the kind of decoration that is
    * used on text in an element, such as an underline or overline.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-decoration-line text-decoration-line @ MDN]]
    */
  lazy val textDecorationLine: StyleProp[String] with s.TextDecoration = textDecorationLineStyle("text-decoration-line")


  /**
    * The text-decoration-style CSS property sets the style of the lines
    * specified by text-decoration-line.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-decoration-style text-decoration-style @ MDN]]
    */
  lazy val textDecorationStyle: StyleProp[String] with s.TextDecorationStyle = textDecorationStyleStyle("text-decoration-style")


  /**
    * The text-decoration-thickness CSS property sets the stroke thickness of the
    * decoration line that is used on text in an element, such as a line-through,
    * underline, or overline.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-decoration-thickness text-decoration-thickness @ MDN]]
    */
  lazy val textDecorationThickness: StyleProp[String] with s.TextDecorationThickness = textDecorationThicknessStyle("text-decoration-thickness")


  /**
    * The text-indent CSS property specifies how much horizontal space should be
    * left before the beginning of the first line of the text content of an element.
    * Horizontal spacing is with respect to the left (or right, for right-to-left
    * layout) edge of the containing block element's box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-indent text-indent @ MDN]]
    */
  lazy val textIndent: StyleProp[String] with u.Length[DSP] = lengthStyle("text-indent")


  /**
    * The text-overflow CSS property determines how overflowed content that is
    * not displayed is signaled to the users. It can be clipped, or display an
    * ellipsis ('…', U+2026 HORIZONTAL ELLIPSIS) or a Web author-defined string.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-overflow text-overflow @ MDN]]
    */
  lazy val textOverflow: StyleProp[String] with s.TextOverflow = textOverflowStyle("text-overflow")


  /**
    * The text-shadow CSS property adds shadows to text. It accepts a comma-separated
    * list of shadows to be applied to the text and text-decorations of the element.
    *
    * Each shadow is specified as an offset from the text, along with optional
    * color and blur radius values.
    *
    * Multiple shadows are applied front-to-back, with the first-specified shadow
    * on top.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-shadow text-shadow @ MDN]]
    */
  lazy val textShadow: StyleProp[String] with s.None[String] = noneStyle("text-shadow")


  /**
    * The text-transform CSS property specifies how to capitalize an element's
    * text. It can be used to make text appear in all-uppercase or all-lowercase,
    * or with each word capitalized.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-transform text-transform @ MDN]]
    */
  lazy val textTransform: StyleProp[String] with s.TextTransform = textTransformStyle("text-transform")


  /**
    * The text-underline-offset CSS property sets the offset distance of an
    * underline text decoration line from its original position.
    *
    * It is not part of the text-decoration shorthand.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-underline-offset text-underline-offset @ MDN]]
    */
  lazy val textUnderlineOffset: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("text-underline-offset")


  /**
    * The CSS text-underline-position property specifies the position of the
    * underline which is set using the text-decoration property underline value.
    *
    * This property inherits and is not reset by the text-decoration shorthand,
    * allowing to easily set it globally for a given document.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/text-underline-position text-underline-position @ MDN]]
    */
  lazy val textUnderlinePosition: StyleProp[String] with s.TextUnderlinePosition = textUnderlinePositionStyle("text-underline-position")


  /**
    * The top CSS property specifies part of the position of positioned elements.
    * It has no effect on non-positioned elements.
    *
    * For absolutely positioned elements (those with position: absolute or
    * position: fixed), it specifies the distance between the top margin edge of
    * the element and the top edge of its containing block.
    *
    * For relatively positioned elements (those with position: relative), it
    * specifies the amount the element is moved below its normal position.
    *
    * When both top and bottom are specified, the element position is
    * over-constrained and the top property has precedence: the computed value
    * of bottom is set to -top, while its specified value is ignored.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/top top @ MDN]]
    */
  lazy val top: StyleProp[String] with s.Auto[String] with u.Length[DSP] = lengthAutoStyle("top")


  /**
    * The CSS transform property lets you modify the coordinate space of the CSS
    * visual formatting model. Using it, elements can be translated, rotated,
    * scaled, and skewed according to the values set.
    *
    * If the property has a value different than none, a stacking context will be
    * created. In that case the object will act as a containing block for
    * position: fixed elements that it contains.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transform transform @ MDN]]
    */
  lazy val transform: StyleProp[String] with s.None[String] = noneStyle("transform")


  /**
    * The transform-origin CSS property lets you modify the origin for
    * transformations of an element. For example, the transform-origin of the
    * rotate() function is the centre of rotation. (This property is applied by
    * first translating the element by the negated value of the property, then
    * applying the element's transform, then translating by the property value.)
    *
    * Not explicitly set values are reset to their corresponding values.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transform-origin transform-origin @ MDN]]
    */
  lazy val transformOrigin: StyleProp[String] with s.BackgroundPosition = backgroundPositionStyle("transform-origin")


  /**
    * The transform-style CSS property determines if the children of the element
    * are positioned in the 3D-space or are flattened in the plane of the element.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transform-style transform-style @ MDN]]
    */
  lazy val transformStyle: StyleProp[String] with s.TransformStyle = transformStyleStyle("transform-style")


  /**
    * The CSS transition property is a shorthand property for transition-property,
    * transition-duration, transition-timing-function, and transition-delay. It
    * allows to define the transition between two states of an element. Different
    * states may be defined using pseudo-classes like :hover or :active or
    * dynamically set using JavaScript.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transition transition @ MDN]]
    */
  lazy val transition: StyleProp[String] = stringStyle("transition")


  /**
    * The transition-delay CSS property specifies the amount of time to wait
    * between a change being requested to a property that is to be transitioned
    * and the start of the transition effect.
    *
    * A value of 0s, or 0ms, indicates that the property will begin to animate its
    * transition immediately when the value changes; positive values will delay
    * the start of the transition effect for the corresponding number of seconds.
    * Negative values cause the transition to begin immediately, but to cause the
    * transition to seem to begin partway through the animation effect.
    *
    * You may specify multiple delays; each delay will be applied to the
    * corresponding property as specified by the transition-property property,
    * which acts as a master list. If there are fewer delays specified than in the
    * master list, missing values are set to the initial value (0s). If there are
    * more delays, the list is simply truncated to the right size. In both case
    * the CSS declaration stays valid.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transition-delay transition-delay @ MDN]]
    */
  lazy val transitionDelay: StyleProp[String] with u.Time[DSP] = timeStyle("transition-delay")


  /**
    * The transition-duration CSS property specifies the number of seconds or
    * milliseconds a transition animation should take to complete. By default,
    * the value is 0s, meaning that no animation will occur.
    *
    * You may specify multiple durations; each duration will be applied to the
    * corresponding property as specified by the transition-property property,
    * which acts as a master list. If there are fewer durations specified than in
    * the master list, the user agent repeat the list of durations. If there are
    * more durations, the list is simply truncated to the right size. In both
    * case the CSS declaration stays valid.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transition-duration transition-duration @ MDN]]
    */
  lazy val transitionDuration: StyleProp[String] with u.Time[DSP] = timeStyle("transition-duration")


  /**
    * The CSS transition-timing-function property is used to describe how the
    * intermediate values of the CSS properties being affected by a transition
    * effect are calculated. This in essence lets you establish an acceleration
    * curve, so that the speed of the transition can vary over its duration.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transition-timing-function transition-timing-function @ MDN]]
    */
  lazy val transitionTimingFunction: StyleProp[String] with s.TimingFunction with u.TimingFunction[SSS] = timingFunctionStyle("transition-timing-function")


  /**
    * The transition-property CSS property is used to specify the names of CSS
    * properties to which a transition effect should be applied.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/transition-property transition-property @ MDN]]
    */
  lazy val transitionProperty: StyleProp[String] = stringStyle("transition-property")


  /**
    * The unicode-bidi CSS property together with the `direction` property relates
    * to the handling of bidirectional text in a document. For example, if a block
    * of text contains both left-to-right and right-to-left text then the
    * user-agent uses a complex Unicode algorithm to decide how to display the
    * text. This property overrides this algorithm and allows the developer to
    * control the text embedding.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/unicode-bidi unicode-bidi @ MDN]]
    */
  lazy val unicodeBidi: StyleProp[String] = stringStyle("unicode-bidi")


  /**
    * The user-select CSS property controls whether the user can select text.
    * This doesn't have any effect on content loaded as part of a browser's user
    * interface (its chrome), except in textboxes.
    *
    * Note: As of 2026-12, Safari does not support this property natively;
    *       it needs -webkit- vendor prefix.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/user-select user-select @ MDN]]
    */
  lazy val userSelect: StyleProp[String] with s.UserSelect = userSelectStyle("user-select")


  /**
    * The vertical-align CSS property specifies the vertical alignment of an
    * inline or table-cell box. It does not apply to block-level elements.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/vertical-align vertical-align @ MDN]]
    */
  lazy val verticalAlign: StyleProp[String] with s.VerticalAlign = verticalAlignStyle("vertical-align")


  /**
    * The visibility CSS property shows or hides an element without changing the
    * layout of a document. The property can also hide rows or columns in a `<table>`.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/visibility visibility @ MDN]]
    */
  lazy val visibility: StyleProp[String] with s.Visibility = visibilityStyle("visibility")


  /**
    * The width CSS property specifies the width of the content area of an element.
    * The content area is inside the padding, border, and margin of the element.
    *
    * The min-width and max-width properties override width.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/width width @ MDN]]
    */
  lazy val width: StyleProp[String] with s.MinMaxLength with s.Auto[String] = minMaxLengthAutoStyle("width")


  /**
    * The white-space CSS property is used to to describe how whitespace inside
    * the element is handled.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/white-space white-space @ MDN]]
    */
  lazy val whiteSpace: StyleProp[String] with s.WhiteSpace = whiteSpaceStyle("white-space")


  /**
    * The widows CSS property defines how many minimum lines must be left on top
    * of a new page, on a paged media. In typography, a widow is the last line of
    * a paragraph appearing alone at the top of a page. Setting the widows property
    * allows to prevent widows to be left.
    *
    * On a non-paged media, like screen, the widows CSS property has no effect.
    *
    * Note: Firefox does not support this property.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/widows widows @ MDN]]
    */
  lazy val widows: StyleProp[Int | String] = intStyle("widows")


  /**
    * The word-break CSS property specifies whether or not the browser should
    * insert line breaks wherever the text would otherwise overflow its content
    * box.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/word-break word-break @ MDN]]
    */
  lazy val wordBreak: StyleProp[String] with s.WordBreak = wordBreakStyle("word-break")


  /**
    * The word-spacing CSS property specifies spacing behavior between tags and
    * words.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/word-spacing word-spacing @ MDN]]
    */
  lazy val wordSpacing: StyleProp[String] with s.Normal[String] with u.Length[DSP] = lengthNormalStyle("word-spacing")


  /**
    * The z-index CSS property specifies the z-order of an element and its
    * descendants. When elements overlap, z-order determines which one covers the
    * other. An element with a larger z-index generally covers an element with a
    * lower one.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/CSS/z-index z-index @ MDN]]
    */
  lazy val zIndex: StyleProp[Int | String] with s.Auto[Int | String] = autoStyle("z-index")


}
