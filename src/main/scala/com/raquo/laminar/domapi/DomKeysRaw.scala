package com.raquo.laminar.domapi

import com.raquo.laminar.codecs.Codec
import com.raquo.laminar.domapi.DomKeysRaw._
import com.raquo.laminar.domext
import org.scalajs.dom

import scala.collection.immutable
import scala.scalajs.js
import scala.scalajs.js.|

trait DomKeysRaw {

  /** Returns `js.undefined` aka `Unit` when attribute is not set on the element. */
  def getAttribute(
    element: dom.Element,
    localName: String,
    namespaceUri: String | Null // nullable
  ): js.UndefOr[String] = {
    val domValue = Codec.foldNullable(namespaceUri)(
      ifNull = {
        element.getAttribute(
          name = localName
        )
      },
      ifValue = { _namespaceUri =>
        element.getAttributeNS(
          namespaceURI = _namespaceUri,
          localName = localName
        )
      }
    )
    if (domValue != null) domValue else js.undefined
  }

  def setAttribute(
    element: dom.Element,
    localName: String,
    qualifiedName: String,
    namespaceUri: String | Null, // nullable
    domValue: String | Null // nullable
  ): Unit = {
    Codec.foldNullable(domValue)(
      ifNull = {
        Codec.foldNullable(namespaceUri)(
          ifNull = {
            element.removeAttribute(
              name = localName
            )
          },
          ifValue = { _namespaceUri =>
            element.removeAttributeNS(
              namespaceURI = _namespaceUri,
              localName = localName
            )
          }
        )
      },
      ifValue = { _domValue =>
        Codec.foldNullable(namespaceUri)(
          ifNull = {
            // See https://github.com/raquo/Laminar/issues/143
            element.setAttribute(
              name = qualifiedName,
              value = _domValue,
            )
          },
          ifValue = { _namespaceUri =>
            element.setAttributeNS(
              namespaceURI = _namespaceUri,
              qualifiedName = qualifiedName,
              value = _domValue
            )
          }
        )
      }
    )
  }

  /** Returns `js.undefined` aka `Unit` when the property is not applicable to the element.
    * If the element type supports this property, it should never be js.undefined,
    * (unless you've set that property on the wrong element).
    */
  def getHtmlProperty[DomV](
    element: dom.html.Element,
    name: String
  ): js.UndefOr[DomV] = {
    element.asInstanceOf[js.Dynamic].selectDynamic(name).asInstanceOf[js.UndefOr[DomV]]
  }

  def setHtmlProperty[DomV](
    element: dom.html.Element,
    name: String,
    value: DomV
  ): Unit = {
    element.asInstanceOf[js.Dynamic].updateDynamic(name)(value.asInstanceOf[js.Any])
  }

  def removeHtmlProperty(
    element: dom.html.Element,
    propName: String,
    reflectedAttrName: Option[String]
  ): Unit = {
    // #TODO[Integrity] Not sure if setting the property to `null` works universally.
    //  - We may need to implement custom adjustments later.
    reflectedAttrName.fold(
      ifEmpty = element.asInstanceOf[js.Dynamic].updateDynamic(propName)(null)
    ) { attrName =>
      element.removeAttribute(attrName)
    }
  }

  def setStyle(
    element: dom.Element,
    styleCssName: String,
    prefixes: immutable.Seq[String],
    styleValue: String | Null
  ): Unit = {
    /** All dom.Element-s are actually stylable. See [[domext.StylableElement]] */
    val stylableElement = element.asInstanceOf[domext.StylableElement]
    // #Note: we use setProperty / removeProperty instead of mutating ref.style directly to support custom CSS props / variables
    Codec.foldNullable(styleValue)(
      ifNull = {
        prefixes.foreach(prefix => stylableElement.style.removeProperty(prefix + styleCssName))
        stylableElement.style.removeProperty(styleCssName)
      },
      ifValue = { _styleValue =>
        prefixes.foreach { prefix =>
          stylableElement.style.setProperty(prefix + styleCssName, _styleValue)
        }
        stylableElement.style.setProperty(styleCssName, _styleValue)
      }
    )
  }

  /** Note: this only gets INLINE style values – those set via the `style` attribute, which includes
    * all style props set by Laminar. It does not account for CSS declarations in `<style>` tags.
    *
    * Returns empty string if the given style property is not defined in this element's inline styles.
    *
    * See https://developer.mozilla.org/en-US/docs/Web/API/CSSStyleDeclaration/getPropertyValue
    * Contrast with [[getComputedStyle]]
    */
  def getInlineStyle(
    element: DomStylableElement,
    styleCssName: String
  ): String = {
    element.style.getPropertyValue(styleCssName)
  }

  /** Returns COMPUTED value of the CSS property. Contrast with [[getInlineStyle]].
    *
    * Returns empty string if the given style property is not defined in this element's inline styles.
    *
    * See https://developer.mozilla.org/en-US/docs/Web/API/Window/getComputedStyle
    */
  def getComputedStyle(
    element: dom.Element,
    styleCssName: String
  ): String = {
    dom.window.getComputedStyle(element).getPropertyValue(styleCssName)
  }
}

object DomKeysRaw {

  // #TODO[scalajsdom] SVG and MathML elements should have .style property too (but not base Element IIUC)
  type DomStylableElement = dom.html.Element | dom.svg.Element

  implicit class DomStylableElementExt(private val el: DomStylableElement) extends AnyVal {
    def style: dom.CSSStyleDeclaration = el.asInstanceOf[dom.html.Element].style
  }
}
