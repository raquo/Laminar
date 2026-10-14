package com.raquo.laminar.nodes

import com.raquo.airstream.ownership.TransferableSubscription
import org.scalajs.dom

/** A reactive [[ChildNode]] that manages its subscriptions.
  *
  * Pre-v18, this logic used to live in [[ReactiveElement]]
  *  - But now [[SentinelNode]] needs this functionality as well
  *  - Note that `dynamicOwner` was also moved into [[OwnerNode]]
  *
  * Which nodes ARE [[ReactiveChildNode]]?
  *  - [[ReactiveElement]]
  *  - [[SentinelNode]]
  *
  * Which nodes ARE NOT [[ReactiveChildNode]]?
  *  - [[RootNode]] - not a child node
  *  - [[TextNode]] - has no subscriptions
  *  - [[CommentNode]] (except its subclass [[SentinelNode]]) - has no subscriptions
  *
  *
  */
trait ReactiveChildNode[+Ref <: dom.Node]
extends ChildNode[Ref]
with OwnerNode[Ref] {

  // @Warning[Fragile] deactivate should not need an isActive guard.
  //  If Laminar starts to cause exceptions here, we need to find the root cause.
  /** This subscription activates and deactivates this node's subscriptions when mounting and
    * unmounting this node. In terms of memory management it's ok because a detached node will
    * not have any active subscriptions here.
    */
  private val pilotSubscription: TransferableSubscription = new TransferableSubscription(
    activate = dynamicOwner.activate,
    deactivate = dynamicOwner.deactivate
  )

  private var maybeOwnerNode: Option[OwnerNode.Base] = None

  /** Note: This can be called even if the owner does not change. */
  override private[laminar] def willSetParent(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Unit = {
    // - For unmounting, we want to disable the subscriptions and run the unmount hooks
    //   while the element is still mounted – that's our current contract.
    // - For all other cases, we call `setPilotOwner` AFTER the node was moved/re-owned,
    //   in `setParent`.
    // - Note: `setPilotOwner` is no-op if `isSameOwner`.
    if (isUnmounting(maybeNextParentAndOwner)) {
      setPilotOwner(maybeNextParentAndOwner)
    }
  }

  /** Don't call setParent directly – willSetParent will not be called.
    * Use the methods defined in [[com.raquo.laminar.domapi.DomTree]] instead.
    */
  override private[laminar] def setParent(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Unit = {
    super.setParent(maybeNextParentAndOwner)
    // - This `setPilotOwner` call below handles every owner change that `willSetParent` didn't.
    // - If `willSetParent` handled it, then `setPilotOwner` sees `isSameOwner` and acts as noop.
    // - For the mounting case, we want the subscriptions to activate and the
    //   mount hooks to run AFTER the node was moved to its new location.
    setPilotOwner(maybeNextParentAndOwner)
  }

  private def isUnmounting(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Boolean = {
    dynamicOwner.isActive && !maybeNextParentAndOwner.exists(_._2.dynamicOwner.isActive)
  }

  private def setPilotOwner(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Unit = {
    val isSameOwner = maybeOwnerNode match {
      case Some(owner) => maybeNextParentAndOwner.exists(_._2 eq owner)
      case None => maybeNextParentAndOwner.isEmpty
    }
    if (!isSameOwner) {
      maybeOwnerNode = maybeNextParentAndOwner.map(_._2)
      maybeNextParentAndOwner.fold(
        ifEmpty = pilotSubscription.clearOwner()
      ) { nextParentAndOwner =>
        val nextOwner = nextParentAndOwner._2
        if (!dynamicOwner.isActive) {
          // In certain edge cases, our current owner can be active while our pilot is not:
          // an owner activates its subscriptions one by one, and ours might not have been
          // reached yet. Detach first, so that `setOwner` does not mistake this for a live
          // transfer and skip activation.
          //
          // See tests in InserterOwnershipSpec:
          //  - "an item a list takes during activation, from a later sibling, still mounts"
          //  - "a dynamic inserter a list takes during activation, from a later sibling, still mounts"
          //  - "an element moved to another mounted element during activation, before its own turn, still mounts"
          pilotSubscription.clearOwner()
        }
        pilotSubscription.setOwner(nextOwner.dynamicOwner)
      }
    }
  }
}
