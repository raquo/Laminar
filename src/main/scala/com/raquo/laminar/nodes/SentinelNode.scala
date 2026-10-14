package com.raquo.laminar.nodes

import org.scalajs.dom

import scala.scalajs.js

/** The LEADING sentinel of an [[com.raquo.laminar.inserters.InsertContext]].
  * It owns the context's content: nodes placed by the inserter follow its lifecycle.
  *
  * Note: TRAILING sentinels are regular [[CommentNode]]-s
  *       as we don't need to hang any subscriptions off of them.
  */
class SentinelNode
extends CommentNode("")
with ReactiveChildNode[dom.Comment] {

  override protected def ownerNodeDebugKind: String = "inserter"

  // Add reference to this `SentinelNode` to the `ref` Node in the DOM.
  // Lets us find this node via [[SentinelNode.findExistingInRef]].
  // Currently this is used in testing only, but we considered following
  // this pattern for all nodes to simplify our children reconciliation
  // algorithms.
  ref
    .asInstanceOf[js.Dynamic]
    .updateDynamic(SentinelNode.refKey)(
      this.asInstanceOf[js.Any]
    )
}

object SentinelNode {

  private val refKey: String = "__laminar__sentinelNode"

  /** The [[SentinelNode]] whose `ref` is `ref`, if such a sentinel exists. */
  private[laminar] def findExistingInRef(ref: dom.Node): js.UndefOr[SentinelNode] = {
    ref.asInstanceOf[js.Dynamic].selectDynamic(refKey).asInstanceOf[js.UndefOr[SentinelNode]]
  }
}
