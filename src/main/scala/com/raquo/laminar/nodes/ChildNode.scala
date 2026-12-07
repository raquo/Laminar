package com.raquo.laminar.nodes

import com.raquo.laminar.domapi.DomApi
import com.raquo.laminar.inserters.{ChildInserter, DiffableInserter, InsertContext, StaticInserter}
import org.scalajs.dom

import scala.annotation.tailrec
import scala.scalajs.js

trait ChildNode[+Ref <: dom.Node]
extends ReactiveNode[Ref]
with StaticInserter
with DiffableInserter {

  // #TODO[API] Subscription ownership now flows through the owner, not through the parent.
  //  So tracking the parent separately is probably redundant now.
  //   - This would also be a cleaner separation – the Laminar structure cares about ownership,
  //     the raw DOM / DomApi structures (also) cares about parent-child relationship.
  //   - #Note we could probably reimplement `maybeParent` just by looking at `maybeOwnerNode`
  //      "recursively" (until we run into a non-sentinel node which equals ref.parentNode),
  //      at least if we always use sentinel nodes nested under the parent node.
  // Stored as given to `setParent`, which avoids allocating a separate `Some(parent)`.
  private var _maybeParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)] = None

  // @deprecated("ChildNode.maybeParent will probably be removed in a future version of Laminar. Try using `node.ref.parentNode` instead. If this does not solve your problem, post your use case in Laminar discord, or file it as an issue in raquo/Laminar.", "18.0.0-M6")
  def maybeParent: Option[ParentNode.Base] = _maybeParentAndOwner.map(_._1)

  /** Whether this node follows `owner`'s lifecycle, i.e. was last placed with that owner. */
  override private[laminar] def isOwnedBy(owner: OwnerNode.Base): Boolean = {
    _maybeParentAndOwner.fold(ifEmpty = false) { currentParentAndOwner =>
      currentParentAndOwner._2 eq owner
    }
  }

  /** Whether following `nextOwner`'s lifecycle would make this node "own itself", i.e.
    * `nextOwner` is this node, or follows this node's lifecycle through a chain of owners.
    *
    * Cheap if `nextOwner` is already our owner: keeping the owner can't create a cycle.
    * Otherwise, walks up `nextOwner`'s chain of owners.
    */
  private[laminar] def wouldOwnItself(nextOwner: OwnerNode.Base): Boolean = {
    if (isOwnedBy(nextOwner)) {
      false
    } else {
      var current: OwnerNode.Base = nextOwner
      var result = false
      var continue = true
      while (continue) {
        if (current eq this) {
          result = true
          continue = false
        } else {
          current match {
            case currentChild: ChildNode[_] =>
              currentChild._maybeParentAndOwner match {
                case Some((_, currentOwner)) => current = currentOwner
                case None => continue = false // detached: end of the chain
              }
            case _ =>
              continue = false // a RootNode: end of the chain
          }
        }
      }
      result
    }
  }

  /**  - Note: Make sure to call [[willSetParent]] before calling this method manually.
    *  - Note: This can be called even if moving element within the same parent.
    *  - Note: This is overridden in [[ReactiveChildNode]] - we use next owner there.
    *
    * @param maybeNextParentAndOwner `None` if this node is being detached. Otherwise, its
    *                                next parent, and the node whose lifecycle it will
    *                                follow – see [[OwnerNode]].
    */
  private[laminar] def setParent(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Unit = {
    _maybeParentAndOwner = maybeNextParentAndOwner
  }

  /** This is called as a notification, BEFORE changes to the real DOM or to the Scala DOM tree are applied.
    *  - Corollary: When this is called, this node's maybeParent reference has not been updated yet.
    *
    * Default implementation is a noop. It is overridden in [[ReactiveChildNode]].
    *
    * Note: This can be called even if moving element within the same parent.
    *
    * Note: This method is NOT automatically called inside [[setParent]] because [[setParent]] is called
    *       AFTER the real DOM was modified. Therefore, IF you call [[setParent]] directly, you need to
    *       also call [[willSetParent]] before that, if you plan to implement that method. However, if you
    *       only call [[setParent]] indirectly, via the methods defined in [[com.raquo.laminar.domapi.DomTree]], those methods
    *       take care of calling [[willSetParent]] for you.
    *
    * @param maybeNextParentAndOwner `None` means this node is about to be detached from
    *                                its parent. See [[setParent]].
    */
  private[laminar] def willSetParent(
    maybeNextParentAndOwner: Option[(ParentNode.Base, OwnerNode.Base)]
  ): Unit = ()

  /** Make this node follow `nextOwner`'s lifecycle, without moving it in the DOM.
    * Does nothing if this node is detached: a detached node has no owner.
    */
  override private[laminar] def transferToOwner(nextOwner: OwnerNode.Base): Unit = {
    maybeParent.foreach { parent =>
      val nextParentAndOwner = Some((parent, nextOwner))
      willSetParent(nextParentAndOwner)
      setParent(nextParentAndOwner)
    }
  }

  override def apply(parentNode: ReactiveElement.Base): Unit = {
    DomApi.appendChild(
      parent = parentNode,
      owner = parentNode,
      child = this,
      slotName = js.undefined
    )
  }

  // -- Inserter methods --

  /** Note: needs to be `lazy` to avoid seeing `null` ref due to trait initialization order. */
  override private[laminar] lazy val stableFirstNode: dom.Node = ref

  override private[laminar] def lastNode: dom.Node = ref

  override private[laminar] def addToDynamicList(
    parent: ReactiveElement.Base,
    listSentinelNode: SentinelNode,
    afterRef: dom.Node,
    listSlotName: js.UndefOr[String]
  ): Boolean = {
    DomApi.insertChildAfter(
      parent = parent,
      owner = listSentinelNode,
      newChild = this,
      referenceChildRef = afterRef,
      slotName = listSlotName
    )
  }

  override private[laminar] def removeFromDynamicList(
    parent: ReactiveElement.Base,
    keepNestedItem: dom.Node => Boolean, // Unused – no nested items to keep
    newKeptItemOwner: OwnerNode.Base // Unused – ditto
  ): Unit = {
    DomApi.removeChild(parent = parent, child = this)
  }

  override private[laminar] def renderOnMount(ctx: InsertContext): Unit = {
    ChildInserter.switchToChild(
      maybeLastSeenChild = js.undefined,
      newChildNodeOpt = this,
      ctx = ctx,
      slotName = js.undefined // no slot of its own – compare to other renderOnMount impls
    )
  }

}

object ChildNode {

  type Base = ChildNode[dom.Node]

  /** Note: This walks up Laminar's element tree, not the real DOM tree.
    * See [[com.raquo.laminar.domapi.DomApi.raw.isDescendantOf]] if you want to check the real DOM tree.
    */
  @tailrec final def isDescendantOf(
    child: ChildNode.Base,
    parent: ParentNode.Base
  ): Boolean = {
    child.maybeParent match {
      case Some(`parent`) => true
      case Some(intermediateParent: ChildNode.Base) => isDescendantOf(intermediateParent, parent)
      case _ => false
    }
  }
}
