package com.raquo.laminar.nodes

import com.raquo.airstream.ownership.DynamicOwner.ActivationState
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

  // @Warning[Fragile] deactivate should not need to check that dynamicOwner is active.
  //  If Laminar starts to cause exceptions here, we need to find the root cause.
  /** This subscription activates and deactivates this node's subscriptions when mounting and
    * unmounting this node. In terms of memory management it's ok because a detached node will
    * not have any active subscriptions here.
    */
  private val pilotSubscription: TransferableSubscription = new TransferableSubscription(
    activate = dynamicOwner.activate,
    deactivate = dynamicOwner.deactivate
  )

  /** Note: This can be called even if the owner does not change. */
  override private[laminar] def willSetParent(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Unit = {
    // `willSetParent` is called before the node is moved in the DOM; `setParent` – after.
    //
    // Usually, `setParent` updates the owner. We only update the owner in `willSetParent` if:
    //
    // 1. Moving the node will unmount it. Its subscriptions must be deactivated while the
    //    node is still in its old place in the DOM. Unmount hooks are based on subscriptions
    //    too, so they need to run at this time too.
    //
    // 2. The node is already unmounting, and an unmount hook is trying to move it. If the
    //    new parent is mounted, `setPilotOwner` throws, because a node can't be mounted
    //    while it's unmounting. Throwing here prevents the DOM from being changed.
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
    // - If `willSetParent` handled it, then the owner is already set, and this is a no-op.
    // - For the mounting case, we want the subscriptions to activate and the
    //   mount hooks to run AFTER the node was moved to its new location.
    setPilotOwner(maybeNextParentAndOwner)
  }

  /** Whether this node is already unmounting, or will be unmounted by this move.
    * This is about its subscriptions, not about its place in the DOM.
    */
  private def isUnmounting(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Boolean = {
    dynamicOwner.activationState match {
      case ActivationState.Inactive =>
        false
      case ActivationState.Deactivating(_) =>
        true
      case ActivationState.Activating(_) | ActivationState.Active(_) =>
        // True if the node is being removed, or moved to an unmounted parent.
        maybeNextParentAndOwner.forall { case (_, nextOwner) =>
          // `Deactivating` is not included in this check on purpose.
          // If the next owner is in that state, `setParent` unmounts the node after
          // the move. If we unmounted it before the move, and the DOM refused the
          // move, the node would remain in its old place, but unmounted.
          nextOwner.dynamicOwner.activationState == ActivationState.Inactive
        }
    }
  }

  private def setPilotOwner(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Unit = {
    // Both branches are no-ops if the owner does not change.
    // Both can throw if this node is unmounting, see `TransferableSubscription.setOwner`.
    maybeNextParentAndOwner.fold(
      ifEmpty = pilotSubscription.clearOwner()
    ) { nextParentAndOwner =>
      pilotSubscription.setOwner(nextParentAndOwner._2.dynamicOwner)
    }
  }
}
