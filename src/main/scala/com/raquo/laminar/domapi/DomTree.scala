package com.raquo.laminar.domapi

import com.raquo.airstream.core.AirstreamError
import com.raquo.airstream.util.CallbackRegistry
import com.raquo.laminar.nodes.{ChildNode, OwnerNode, ParentNode}
import org.scalajs.dom

import scala.scalajs.js

trait DomTree {

  protected val raw: DomTreeRaw

  /** If true, Laminar will report exceptions thrown by DOM operations
    * (as well as some aspects of Laminar DOM logic) to Airstream
    * unhandled errors. Otherwise, they will be swallowed.
    *
    * These exceptions happen when attempting to perform invalid DOM
    * operations, such as trying to make an element its own child.
    *
    * Prior to v18.0.0, Laminar would always swallow DOM operations
    * exceptions.
    *
    * Generally, this setting should not be disabled except temporarily
    * (e.g. to help with migration / debugging / testing).
    */
  var shouldReportDomErrors: Boolean = true

  /** Reports an exception thrown by the DOM as a [[DomError]] of the exception's kind.
    *
    * @param operation e.g. "Can not append `span` to `div`". The browser's message is
    *                  appended to it. Only evaluated if the error is reported.
    */
  def maybeReportDomError(e: dom.DOMException, operation: => String): Unit = {
    if (shouldReportDomErrors) {
      AirstreamError.sendUnhandledError(
        new DomError(e.name, s"$operation: ${e.message}")
      )
    }
  }

  /** @param kind        See [[DomError.kind]]
    * @param description Only evaluated if the error is reported.
    */
  def maybeReportDomError(kind: String, description: => String): Unit = {
    if (shouldReportDomErrors) {
      AirstreamError.sendUnhandledError(new DomError(kind, description))
    }
  }

  /** Callbacks that Laminar calls with every intruder it finds: a node that something outside
    * of Laminar (e.g. a browser extension, or a page translator) put inside an inserter's span.
    * See notes/intruders.md for when Laminar finds intruders, and what it does with them.
    *
    * There are no callbacks by default, so intruders aren't reported. A callback is called
    * while the intruder is still in its place, before Laminar removes it (if it does).
    * A callback may remove the intruder itself, but must not otherwise change the DOM.
    *
    * Use `register` and `unregister` to add and remove callbacks. `send` is for Laminar.
    */
  val untrackedNodeAlerts: CallbackRegistry[dom.Node] = new CallbackRegistry[dom.Node](name = "untracked node")

  /** Reports the intruder as a [[DomError]] of kind [[DomError.UntrackedNode]],
    * if [[shouldReportDomErrors]]. Register it with `untrackedNodeAlerts.register`.
    */
  val untrackedNodeDomErrorCallback: dom.Node => Unit = { node =>
    maybeReportDomError(
      DomError.UntrackedNode,
      s"Found unexpected node not tracked by Laminar in an inserter in ${quoteParent(node)}: ${quoteNode(node)}"
    )
  }

  /** e.g. "`div#main`", for error descriptions. */
  private[laminar] def quoteNode(node: dom.Node): String = {
    s"`${DomApi.debugNodeDescription(node)}`"
  }

  private[laminar] def quoteParent(node: dom.Node): String = {
    if (node.parentNode == null) {
      "(detached)"
    } else {
      quoteNode(node.parentNode)
    }
  }

  // @Note End users, you should achieve your DOM manipulation goals using the many <-- and --> methods that Laminar offers.
  //  Those arrow methods are in fact very flexible. Only use the methods below when really needed, and even then, very carefully.
  //  The methods below are safe to use IFF you're not doing crazy stuff.
  //  - For example, don't mess with nodes managed by any other Laminar code such as `child <-- ...` or `children <-- ...`.
  //  - Also, avoid inserting / removing / moving RELEVANT nodes while any other DOM update operation is in process
  //    - You don't want to affect the DOM subtree that is being modified with your own ad hoc modifications
  //    - It should be ok to update UNRELATED nodes though
  //  If using these methods directly, you MUST provide the correct `owner` – the node whose lifecycle the inserted child will follow: pass `parent` to
  //  place the child like a static child of `parent`. Inserters pass their own leading sentinel node.

  /** Note: can also be used to move children, even within the same parent
    *
    * @param owner node that will own `child`'s subscriptions.
    *              - For static cases, this is typically `parent`
    *              - For dynamic inserters, this is typically the inserter's sentinel node.
    *
    * @return Whether child was successfully appended
    */
  def appendChild(
    parent: ParentNode.Base,
    owner: OwnerNode.Base,
    child: ChildNode.Base,
    slotName: js.UndefOr[String]
  ): Boolean = {
    val nextParentAndOwner = Some((parent, owner))
    child.willSetParent(nextParentAndOwner) // unmount hooks see the element's old slot.

    // 1. Update DOM
    child.applySlot(parent, slotName)
    val maybeDomError = raw.appendChild(parent = parent.ref, child = child.ref)
    maybeDomError.foreach { err =>
      maybeReportDomError(err, s"Can not append ${quoteNode(child.ref)} to ${quoteNode(parent.ref)}")
    }
    val appended = maybeDomError.isEmpty
    if (appended) {
      // 3. Update child
      child.setParent(nextParentAndOwner)
    }
    appended
  }

  /** Removes child from parent, and sets child's ownerNode to None too.
    *
    * @return Whether child was successfully removed */
  def removeChild(
    parent: ParentNode.Base,
    child: ChildNode.Base
  ): Boolean = {
    var removed = false
    if (child.ref.parentNode == parent.ref) {
      child.willSetParent(maybeNextParentAndOwner = None)
      val maybeDomError = raw.removeChild(parent = parent.ref, child = child.ref)
      maybeDomError.foreach { err =>
        maybeReportDomError(err, s"Can not remove ${quoteNode(child.ref)} from ${quoteNode(parent.ref)}")
      }
      removed = maybeDomError.isEmpty
      if (removed) {
        child.setParent(maybeNextParentAndOwner = None)
      }
    }
    removed
  }

  /**
    * @param owner node that will own `newChild`'s subscriptions.
    *              - For static cases, this is typically `parent`
    *              - For dynamic inserters, this is typically the inserter's sentinel node.
    */
  def insertChildBefore(
    parent: ParentNode.Base,
    owner: OwnerNode.Base,
    newChild: ChildNode.Base,
    referenceChildRef: dom.Node,
    slotName: js.UndefOr[String]
  ): Boolean = {
    val nextParentAndOwner = Some((parent, owner))
    newChild.willSetParent(nextParentAndOwner)
    newChild.applySlot(parent, slotName)
    val maybeDomError = raw.insertBefore(
      parent = parent.ref,
      newChild = newChild.ref,
      referenceChild = referenceChildRef
    )
    maybeDomError.foreach { err =>
      maybeReportDomError(err, s"Can not insert ${quoteNode(newChild.ref)} into ${quoteNode(parent.ref)} before ${quoteNode(referenceChildRef)}")
    }
    val inserted = maybeDomError.isEmpty
    if (inserted) {
      newChild.setParent(nextParentAndOwner)
    }
    inserted
  }

  /**
    * @param owner node that will own `newChild`'s subscriptions.
    *              - For static cases, this is typically `parent`
    *              - For dynamic inserters, this is typically the inserter's sentinel node.
    */
  def insertChildAfter(
    parent: ParentNode.Base,
    owner: OwnerNode.Base,
    newChild: ChildNode.Base,
    referenceChildRef: dom.Node,
    slotName: js.UndefOr[String]
  ): Boolean = {
    val nextParentAndOwner = Some((parent, owner))
    newChild.willSetParent(nextParentAndOwner)
    newChild.applySlot(parent, slotName)
    val maybeDomError = raw.insertAfter(
      parent = parent.ref,
      newChild = newChild.ref,
      referenceChild = referenceChildRef
    )
    maybeDomError.foreach { err =>
      maybeReportDomError(err, s"Can not insert ${quoteNode(newChild.ref)} into ${quoteNode(parent.ref)} after ${quoteNode(referenceChildRef)}")
    }
    val inserted = maybeDomError.isEmpty
    if (inserted) {
      newChild.setParent(nextParentAndOwner)
    }
    inserted
  }

  /** Note: this method can also be used to move children,
    * even within the same parent
    *
    * @param owner node that will own `child`'s subscriptions.
    *              - For static cases, this is typically `parent`
    *              - For dynamic inserters, this is typically the inserter's sentinel node.
    *
    * @return Whether child was successfully inserted
    */
  def insertChildAtIndex(
    parent: ParentNode.Base,
    owner: OwnerNode.Base,
    child: ChildNode.Base,
    index: Int,
    slotName: js.UndefOr[String]
  ): Boolean = {
    var inserted = false
    val nextParentAndOwner = Some((parent, owner))

    child.willSetParent(nextParentAndOwner)
    child.applySlot(parent, slotName)

    val children = parent.ref.childNodes
    val maybeDomError = if (index < children.length) {
      val referenceChild = children(index)
      raw.insertBefore(
        parent = parent.ref,
        newChild = child.ref,
        referenceChild = referenceChild
      )
    } else {
      raw.appendChild(parent = parent.ref, child = child.ref)
    }
    maybeDomError.foreach { err =>
      maybeReportDomError(err, s"Can not insert ${quoteNode(child.ref)} into ${quoteNode(parent.ref)} at index $index")
    }
    inserted = maybeDomError.isEmpty

    if (inserted) {
      child.setParent(nextParentAndOwner)
    }

    inserted
  }

  /** If the DOM would refuse the replacement (`oldChild` is not in `parent`, or `newChild`
    * contains `parent`), reports the error and does nothing, so `oldChild` stays mounted.
    *
    * If `oldChild eq newChild` and it's in `parent`, does nothing, and returns true:
    * the node stays as it is, with its current owner and slot.
    *
    * @param owner node that will own `newChild`'s subscriptions.
    *              - For static cases, `owner` is typically `parent`
    *              - For dynamic inserters, `owner` is typically the inserter's sentinel node.
    *              - #Note: If `newChild eq oldChild`, `owner` is ignored.
    *
    * @return Whether `newChild` is now in `oldChild`'s place, including when they're the
    *         same node.
    */
  def replaceChild(
    parent: ParentNode.Base,
    owner: OwnerNode.Base,
    oldChild: ChildNode.Base,
    newChild: ChildNode.Base,
    slotName: js.UndefOr[String]
  ): Boolean = {
    // Check what the DOM would refuse before the willSetParent-s: those unmount `oldChild`
    // (and maybe `newChild`), which can't be undone if the DOM then refuses.
    if (oldChild.ref.parentNode ne parent.ref) {
      maybeReportDomError(
        DomError.NotFoundError,
        s"Can not replace ${quoteNode(oldChild.ref)} with ${quoteNode(newChild.ref)}: the old node is not a child of ${quoteNode(parent.ref)}"
      )
      false
    } else if (oldChild eq newChild) {
      // Keep it as it is. Not reassigning `owner`: that could e.g. end the parking of
      // `onMountInsert` content (see `InsertContext.isOwnContent`).
      true
    } else if (
      (newChild.ref eq parent.ref) ||
      raw.isDescendantOf(parent.ref, ancestor = newChild.ref)
    ) {
      maybeReportDomError(
        DomError.HierarchyRequestError,
        s"Can not replace ${quoteNode(oldChild.ref)} with ${quoteNode(newChild.ref)}: the new node is or contains the parent ${quoteNode(parent.ref)}"
      )
      false
    } else {
      val newChildNextParentAndOwner = Some((parent, owner))

      oldChild.willSetParent(maybeNextParentAndOwner = None)
      newChild.willSetParent(newChildNextParentAndOwner)
      newChild.applySlot(parent, slotName)

      // Can only fail if the will-steps' unmount callbacks moved these nodes.
      val maybeDomError = raw.replaceChild(
        parent = parent.ref,
        newChild = newChild.ref,
        oldChild = oldChild.ref
      )
      maybeDomError.foreach { err =>
        maybeReportDomError(err, s"Can not replace ${quoteNode(oldChild.ref)} with ${quoteNode(newChild.ref)} in ${quoteNode(parent.ref)}")
      }
      val replaced = maybeDomError.isEmpty

      if (replaced) {
        oldChild.setParent(maybeNextParentAndOwner = None)
        newChild.setParent(newChildNextParentAndOwner)
      }
      replaced
    }
  }
}
