package com.raquo.laminar.nodes

import org.scalajs.dom

/** ParentNode can contain other nodes. Subtypes:
  *  - [[ReactiveElement]]
  *  - [[RootNode]]
  *
  * #TODO[API] Do we still need this type? It has no logic anymore.
  *
  * #TODO[Scala3] The type bound should be dom.Element | dom.ShadowRoot,
  *  but that is not possible in Scala 2.
  */
trait ParentNode[+Ref <: dom.Node]
extends OwnerNode[Ref]

object ParentNode {

  type Base = ParentNode[dom.Node]

}
