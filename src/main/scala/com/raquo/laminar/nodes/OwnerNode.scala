package com.raquo.laminar.nodes

import com.raquo.airstream.ownership.DynamicOwner
import com.raquo.laminar.domapi.DomApi
import org.scalajs.dom

/** A node that owns / manages the lifecycle of the nodes placed under it:
  *  - [[ParentNode]] owns its static children
  *  - An inserter's [[SentinelNode]] owns the nodes that the inserter renders.
  */
trait OwnerNode[+Ref <: dom.Node] extends ReactiveNode[Ref] {

  private[laminar] val dynamicOwner: DynamicOwner = new DynamicOwner(
    onAccessAfterKilled = () => {
      val path = DomApi.debugPath(ref).mkString(" > ")
      throw new Exception(s"Attempting to use owner of unmounted `$ownerNodeDebugKind`: $path")
    }
  )

  /** Default value, for elements. Overridden in [[SentinelNode]] */
  protected def ownerNodeDebugKind: String = "element"
}

object OwnerNode {

  type Base = OwnerNode[dom.Node]
}
