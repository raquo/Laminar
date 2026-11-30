package com.raquo.laminar.keys

import com.raquo.laminar.codecs.Codec
import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.nodes.ReactiveElement

import scala.scalajs.js.|

/**
  * This class represents an Attribute that applies to any type of Element (HTML, SVG, MathML),
  * such as `id` and `tabindex`, and `data-*` attributes.
  *
  * Most attrs are more specific: [[HtmlAttr]], [[SvgAttr]], [[MathMlAttr]].
  *
  * [[AriaAttr]] is a subclass of [[GlobalAttr]].
  *
  * Laminar [[GlobalAttr]]-s are a subset of [[https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Global_attributes @ HTML global attrs]].
  * The latter are "global" within HTML only.
  *
  * [[GlobalAttr]] only includes attrs with simple values.
  * Composite global attrs (e.g. `class`, `role`) are defined as [[CompositeAttr]] instead.
  *
  * @tparam V type of values that this Attribute can be set to
  */
class GlobalAttr[V](
  override val name: String,
  override val codec: Codec[V, String]
) extends SimpleAttr[GlobalAttr[V], V, ReactiveElement.Base] {

  override lazy val maybe: GlobalAttr[Option[V]] = {
    GlobalAttr(name, codec.optAsNull)
  }
}

object GlobalAttr {

  def apply[V](name: String, codec: Codec[V, String]): GlobalAttr[V] = {
    if (name == "slot") {
      // Special case to keep slot tracking in sync – see impl.
      new SlotGlobalAttr(name, codec)
    } else {
      new GlobalAttr(name, codec)
    }
  }

  /** Setting the `slot` attr manually must reset the element's record of the
    * slot name Laminar applied, so that a later [[com.raquo.laminar.nodes.Slot]]
    * destination whose name coincides with that record still re-applies its slot.
    * See [[com.raquo.laminar.nodes.ReactiveElement.applySlot]].
    */
  class SlotGlobalAttr[V](
    name: String,
    codec: Codec[V, String]
  ) extends GlobalAttr[V](name, codec) {

    override protected def set(el: ReactiveElement.Base, value: V | Null): Unit = {
      DomApi.setAttribute(el, this, value)
      el.forgetAppliedSlotName()
    }
  }
}
