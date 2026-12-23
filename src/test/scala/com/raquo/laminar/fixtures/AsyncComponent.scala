package com.raquo.laminar.fixtures

import com.raquo.laminar.nodes.ReactiveElement
import com.raquo.laminar.tags.CustomHtmlTag
import org.scalajs.dom

import scala.collection.mutable
import scala.scalajs.js

/** A bare custom element, for tests of web components whose readiness is async. */
class AsyncComponent extends dom.HTMLElement

object AsyncComponent {

  val tagName = "async-component"

  private var isRegistered = false

  /** A custom element name can only be defined once per JS runtime. */
  def register(): Unit = {
    if (!isRegistered) {
      dom.window.customElements.define(tagName, js.constructorOf[AsyncComponent])
      isRegistered = true
    }
  }
}

/** Holds back the readiness of [[AsyncComponent]] elements created with [[tag]]: each
  * `onMount*` readiness callback waits until the test calls [[makeReady]] for its element,
  * unless the element is [[markReady marked as ready]].
  */
class ReadinessGate {

  AsyncComponent.register()

  private val pending: mutable.Buffer[(dom.Element, () => Unit)] = mutable.Buffer()

  private val readyElements: mutable.Buffer[dom.Element] = mutable.Buffer()

  val tag: CustomHtmlTag[dom.html.Element] = new CustomHtmlTag[dom.html.Element](
    name =
      AsyncComponent.tagName,
    whenElementRendered =
      (el: dom.Element) =>
        (callback: () => Unit) => {
          if (readyElements.exists(_ eq el)) {
            callback()
          } else {
            pending += ((el, callback))
          }
          ()
        }
  )

  /** From now on, readiness callbacks for `element` run right away, as for an element that
    * has rendered already, until [[markNotReady]]. Callbacks queued before are not affected.
    */
  def markReady(element: ReactiveElement.Base): Unit = {
    if (!readyElements.exists(_ eq element.ref)) {
      readyElements += element.ref
    }
  }

  /** Undo [[markReady]]: from now on, readiness callbacks for `element` wait again. */
  def markNotReady(element: ReactiveElement.Base): Unit = {
    readyElements --= readyElements.filter(_ eq element.ref)
  }

  /** Run the readiness callbacks waiting for `element`, in the order they were queued. */
  def makeReady(element: ReactiveElement.Base): Unit = {
    val (ready, notReady) = pending.partition(_._1 eq element.ref)
    pending.clear()
    pending ++= notReady
    ready.foreach(_._2())
  }

  /** The number of readiness callbacks waiting for `element`. */
  def numPending(element: ReactiveElement.Base): Int = {
    pending.count(_._1 eq element.ref)
  }
}
