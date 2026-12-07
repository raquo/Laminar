package com.raquo.laminar.domapi

import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.{JavaScriptException, |}

trait DomTreeRaw {

  def appendChild(
    parent: dom.Node,
    child: dom.Node
  ): Option[dom.DOMException] = {
    try {
      parent.appendChild(child)
      None
    } catch {
      // @TODO[Integrity] Does this only catch DOM exceptions? (here and in other methods)
      case JavaScriptException(e: dom.DOMException) => Some(e)
    }
  }

  def removeChild(
    parent: dom.Node,
    child: dom.Node
  ): Option[dom.DOMException] = {
    try {
      parent.removeChild(child)
      None
    } catch {
      case JavaScriptException(e: dom.DOMException) => Some(e)
    }
  }

  def insertBefore(
    parent: dom.Node,
    newChild: dom.Node,
    referenceChild: dom.Node
  ): Option[dom.DOMException] = {
    try {
      parent.insertBefore(newChild = newChild, refChild = referenceChild)
      None
    } catch {
      case JavaScriptException(e: dom.DOMException) => Some(e)
    }
  }

  def insertAfter(
    parent: dom.Node,
    newChild: dom.Node,
    referenceChild: dom.Node
  ): Option[dom.DOMException] = {
    try {
      val refChild = if (referenceChild.parentNode eq parent) {
        referenceChild.nextSibling
      } else {
        // - In this branch, `referenceChild` is not a child of parent,
        //   therefore inserting must fail.
        // - We use `referenceChild` here instead of `referenceChild.nextSibling`
        //   as a hack, because this `nextSibling` could legitimately be null
        //   (which would cause `insertBefore` to append instead of throw),
        // - So we rely on `insertBefore` throwing its DOMException
        //   instead of emulating this throw ourselves.
        referenceChild
      }
      parent.insertBefore(newChild = newChild, refChild = refChild)
      None
    } catch {
      case JavaScriptException(e: dom.DOMException) => Some(e)
    }
  }

  def replaceChild(
    parent: dom.Node,
    newChild: dom.Node,
    oldChild: dom.Node
  ): Option[dom.DOMException] = {
    try {
      parent.replaceChild(newChild = newChild, oldChild = oldChild)
      None
    } catch {
      case JavaScriptException(e: dom.DOMException) => Some(e)
    }
  }

  //
  // Tree query functions
  //

  def indexOfChild(
    parent: dom.Node,
    child: dom.Node
  ): Int = {
    parent.childNodes.indexOf(child)
  }

  /** Whether `node` is inside `ancestor`, also looking through shadow roots:
    * a node in a shadow tree is a descendant of the shadow root, its host,
    * and the host's ancestors. This is how the DOM checks that an insertion
    * would not create a cycle.
    *
    * Note: This checks the real DOM tree, not the Laminar DOM tree.
    * See [[ChildNode.isDescendantOf]] if you want to walk up Laminar's tree instead.
    */
  final def isDescendantOf(node: dom.Node, ancestor: dom.Node): Boolean = {
    // A node and its descendants, even across shadow roots, are either all in a document,
    // or all not in one. This is O(1) in browsers, and settles the common case of
    // placing a fresh node into a mounted parent.
    if (node eq ancestor) {
      false
    } else if (isConnected(node) != isConnected(ancestor)) {
      false
    } else {
      var current = node
      var result = false
      while (!result && current != null) {
        if (ancestor.contains(current)) {
          result = true
        } else {
          current = shadowRootHost(getRootNode(current)).orNull
        }
      }
      result
    }
  }

  @inline private[laminar] def shadowRootHost(rootNode: dom.Node): js.UndefOr[dom.Node] = {
    if (rootNode.nodeType == dom.Node.DOCUMENT_FRAGMENT_NODE) {
      // Only ShadowRoot subtype of DocumentFragment has a host property.
      // BUT – <a> elements do have a `host` field, but they contain the URL host.
      //       They go into the other branch, along with all other elements.
      // #TODO[OSS] upstream ShadowRoot type and its host field to scalajs-dom later
      rootNode.asInstanceOf[js.Dynamic].host.asInstanceOf[js.UndefOr[dom.Node]]
    } else {
      js.undefined
    }
  }

  // -- Missing scala-js-dom interfaces --

  /** The read-only isConnected property of the Node interface returns a boolean
    * indicating whether the node is connected (directly or indirectly) to a Document object.
    *
    * [[https://developer.mozilla.org/en-US/docs/Web/API/Node/isConnected MDN]]
    */
  @inline private[laminar] def isConnected(node: dom.Node): Boolean = {
    // #TODO[OSS] upstream to scalajs-dom later
    node.asInstanceOf[js.Dynamic].isConnected.asInstanceOf[Boolean]
  }

  /** The getRootNode() method of the Node interface returns the context object's root,
    * which optionally includes the shadow root if it is available.
    */
  @inline private[laminar] def getRootNode(node: dom.Node): dom.Node = {
    // #TODO[OSS] upstream to scalajs-dom later
    node.asInstanceOf[js.Dynamic].getRootNode().asInstanceOf[dom.Node]
  }
}
