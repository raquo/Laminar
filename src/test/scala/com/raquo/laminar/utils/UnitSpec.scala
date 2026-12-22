package com.raquo.laminar.utils

import com.raquo.airstream.core.AirstreamError
import com.raquo.domtestutils.Utils
import com.raquo.domtestutils.scalatest.{Matchers, MountSpec}
import com.raquo.laminar.api.L.DomApi
import com.raquo.laminar.nodes.{ChildNode, ReactiveElement}
import org.scalactic.source.Position
import org.scalajs.dom
import org.scalatest.{BeforeAndAfterAll, Failed, Outcome}
import org.scalatest.funspec.AnyFunSpec

import scala.collection.mutable

class UnitSpec
extends AnyFunSpec
with LaminarSpec
with MountSpec
with Matchers
with Utils
with BeforeAndAfterAll {

  // We install a *collecting* unhandled-error callback for the whole suite, not a rethrowing
  // one. `AirstreamError.unsafeRethrowErrorCallback` throws synchronously from inside
  // `sendUnhandledError`, i.e. mid-transaction-propagation, which aborts Airstream's transaction
  // machinery before it can clean up. That corrupts global transaction state and cascades
  // failures into unrelated later tests. Collecting the error instead lets propagation finish
  // cleanly; `withFixture` then fails the specific test that leaked it. Error-path tests use
  // `withCollectedAirstreamErrors` to intercept expected errors before they reach this buffer,
  // or `assertUnhandledErrors` to check the errors that are already in it.
  private val leakedErrors = mutable.Buffer[Throwable]()

  private val leakCollectorCallback: Throwable => Unit = leakedErrors += _

  // Intruder reports are off by default in Laminar, but on in tests, like unhandled errors:
  // a test that finds intruders it doesn't expect fails, unless it intercepts them with
  // `withCollectedIntruders`.
  private val leakedIntruders = mutable.Buffer[dom.Node]()

  private val intruderLeakCollectorCallback: dom.Node => Unit = leakedIntruders += _

  override protected def beforeAll(): Unit = {
    AirstreamError.unregisterUnhandledErrorCallback(AirstreamError.consoleErrorCallback)
    AirstreamError.registerUnhandledErrorCallback(leakCollectorCallback)
    DomApi.untrackedNodeAlerts.register(intruderLeakCollectorCallback)
  }

  override protected def afterAll(): Unit = {
    AirstreamError.registerUnhandledErrorCallback(AirstreamError.consoleErrorCallback)
    AirstreamError.unregisterUnhandledErrorCallback(leakCollectorCallback)
    DomApi.untrackedNodeAlerts.unregister(intruderLeakCollectorCallback)
  }

  /** Fail the test that leaked unhandled Airstream errors or intruder reports, rather than
    * letting them corrupt shared state and surface as failures in unrelated later tests.
    */
  override def withFixture(test: NoArgTest): Outcome = {
    leakedErrors.clear()
    leakedIntruders.clear()
    val outcome = super.withFixture(test)
    val leaked = leakedErrors.toList
    val leakedIntruderNodes = leakedIntruders.toList
    leakedErrors.clear()
    leakedIntruders.clear()
    if (outcome.isSucceeded && leaked.nonEmpty) {
      Failed(new Exception(
        s"Test leaked ${leaked.size} unhandled Airstream error(s) not intercepted by " +
          s"`withCollectedAirstreamErrors`, nor expected with `assertUnhandledErrors`: ${leaked.map(AirstreamError.getFullMessage).mkString("; ")}"
      ))
    } else if (outcome.isSucceeded && leakedIntruderNodes.nonEmpty) {
      Failed(new Exception(
        s"Test leaked ${leakedIntruderNodes.size} intruder report(s) not intercepted by " +
          s"`withCollectedIntruders`: ${leakedIntruderNodes.map(DomApi.debugNodeDescription).mkString("; ")}"
      ))
    } else {
      if (leaked.nonEmpty) {
        // The test failed anyway, but these errors can be the reason why, e.g. if an
        // assertion failed inside a mount hook.
        println(s"Unhandled errors in `${test.name}`: ${leaked.map(AirstreamError.getFullMessage).mkString("; ")}")
      }
      outcome
    }
  }

  /** A fresh [[EventTracker]] for asserting on the ordered sequence of element / lifecycle events. */
  def createEventTracker(): EventTracker = new EventTracker()

  /** Assert the EXACT messages of all unhandled Airstream errors reported since the test
    * started, or since the last time this was called, in order. Pass no arguments to
    * assert that there were none.
    *
    * Errors that are never asserted fail the test, so this is only needed for errors
    * that are expected, and to pin which section of the test does or doesn't report
    * them.
    *
    * {{{
    *   withClue("unmount:") {
    *     isShown.set(false)
    *     tracker.assertEvents(_.unmounted("a")).clear()
    *     assertUnhandledErrors("error in a's unmount hook")
    *   }
    * }}}
    */
  def assertUnhandledErrors(
    expectedMessages: String*
  )(implicit
    pos: Position
  ): Unit = {
    val actualMessages = leakedErrors.toList.map(_.getMessage)
    leakedErrors.clear()
    if (actualMessages != expectedMessages.toList) {
      fail(
        "Unhandled errors mismatch.\n" +
          s"  expected (${expectedMessages.size}): ${expectedMessages.mkString("[", "; ", "]")}\n" +
          s"  actual   (${actualMessages.size}): ${actualMessages.mkString("[", "; ", "]")}"
      )
    }
  }

  /** Run `body` with unhandled Airstream errors collected into the provided buffer instead of
    * counting as leaks, restoring the suite's default leak collector afterwards even if `body`
    * throws.
    *
    * Useful for asserting that Laminar reports (rather than throws on) a recoverable condition,
    * e.g. a DOM exception, or an externally-inserted node found inside a tracked span. Replaces
    * the register / try / finally / unregister boilerplate previously inlined in several specs.
    *
    * {{{
    *   withCollectedAirstreamErrors { errors =>
    *     bus.emit(badValue)
    *     assert(errors.size == 1)
    *   }
    * }}}
    */
  def withCollectedAirstreamErrors(body: mutable.Buffer[Throwable] => Unit): Unit = {
    val errors = mutable.Buffer[Throwable]()
    val collectingCallback: Throwable => Unit = errors += _
    try {
      AirstreamError.unregisterUnhandledErrorCallback(leakCollectorCallback)
      AirstreamError.registerUnhandledErrorCallback(collectingCallback)
      body(errors)
    } finally {
      AirstreamError.unregisterUnhandledErrorCallback(collectingCallback)
      AirstreamError.registerUnhandledErrorCallback(leakCollectorCallback)
    }
  }

  /** Run `body` with intruder reports (see `DomApi.untrackedNodeAlerts`) collected into the
    * provided buffer instead of counting as leaks, restoring the suite's default leak collector
    * afterwards even if `body` throws.
    *
    * {{{
    *   withCollectedIntruders { intruders =>
    *     bus.emit(List(a))
    *     assert(intruders.toList == List(foreignNode))
    *   }
    * }}}
    */
  def withCollectedIntruders(body: mutable.Buffer[dom.Node] => Unit): Unit = {
    val intruders = mutable.Buffer[dom.Node]()
    val collectingCallback: dom.Node => Unit = intruders += _
    try {
      DomApi.untrackedNodeAlerts.unregister(intruderLeakCollectorCallback)
      DomApi.untrackedNodeAlerts.register(collectingCallback)
      body(intruders)
    } finally {
      DomApi.untrackedNodeAlerts.unregister(collectingCallback)
      DomApi.untrackedNodeAlerts.register(intruderLeakCollectorCallback)
    }
  }

  /** Run `body` with no intruder callbacks registered at all, as in Laminar's default setup. */
  def withoutIntruderCallbacks(body: => Unit): Unit = {
    try {
      DomApi.untrackedNodeAlerts.unregister(intruderLeakCollectorCallback)
      body
    } finally {
      DomApi.untrackedNodeAlerts.register(intruderLeakCollectorCallback)
    }
  }

  /** Mutate the DOM behind Laminar's back, as a third-party script or browser extension might.
    *
    * These go straight to the raw browser API and deliberately do NOT route through Laminar's
    * `DomApi`, so Laminar is not notified and its `InsertContext` bookkeeping goes stale — which
    * is exactly the condition these helpers exist to set up. Use them to test that Laminar stays
    * correct (recovers, or reports) when the DOM changes underneath it.
    */
  object external {

    /** Detach `child` from its current parent without telling Laminar. */
    def removeChild(child: ChildNode.Base): Unit = {
      val ref = child.ref
      val parent = ref.parentNode
      if (parent != null) {
        parent.removeChild(ref)
      }
    }

    /** Insert a raw `newChild` node right before `referenceChild`, without telling Laminar. */
    def insertBefore(newChild: dom.Node, referenceChild: ChildNode.Base): Unit = {
      referenceChild.ref.parentNode.insertBefore(newChild, referenceChild.ref)
    }

    /** Insert a raw `newChild` node right after `referenceChild`, without telling Laminar.
      * Handy for wedging a node between the last tracked item and a trailing sentinel.
      */
    def insertAfter(newChild: dom.Node, referenceChild: ChildNode.Base): Unit = {
      val ref = referenceChild.ref
      ref.parentNode.insertBefore(newChild, ref.nextSibling)
    }

    /** Append a raw `newChild` node to `parent`, without telling Laminar. */
    def appendChild(parent: ReactiveElement.Base, newChild: dom.Node): Unit = {
      parent.ref.appendChild(newChild)
    }
  }

}
