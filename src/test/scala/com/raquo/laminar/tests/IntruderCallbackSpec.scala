package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.CollectionCommand
import com.raquo.laminar.utils.UnitSpec
import org.scalajs.dom

import scala.collection.mutable

/** `DomApi.untrackedNodeAlerts`: how Laminar tells the user about intruders (nodes that
  * something outside of Laminar put inside an inserter's span). By default, there are no
  * callbacks, so intruders aren't reported. See notes/intruders.md.
  *
  * These tests start from Laminar's default (no callbacks), instead of the test suite's
  * default intruder collector.
  */
class IntruderCallbackSpec extends UnitSpec {

  private def foreignEl(tag: String, text: String): dom.Element = {
    val el = dom.document.createElement(tag)
    el.textContent = text
    el
  }

  it("by default, intruders are not reported, and are still handled") {
    withoutIntruderCallbacks {
      val a = span("a")
      val b = span("b")
      val x = foreignEl("div", "X")
      val cmdBus = new EventBus[CollectionCommand[Node]]
      mount(div(children.command <-- cmdBus.events))
      cmdBus.emit(CollectionCommand.Append(a))
      cmdBus.emit(CollectionCommand.Append(b))
      external.insertBefore(x, referenceChild = b)

      withCollectedAirstreamErrors { errors =>
        cmdBus.emit(CollectionCommand.RemoveAll)
        assert(errors.isEmpty)
      }
      assert(x.parentNode == null)
      expectNode(div.of(sentinel, sentinel))
    }
  }

  it("registered callbacks get every intruder, in registration order, while it's still in place") {
    withoutIntruderCallbacks {
      val log = mutable.Buffer[String]()
      val a = span("a")
      val x1 = foreignEl("div", "X1")
      val x2 = foreignEl("div", "X2")
      val cmdBus = new EventBus[CollectionCommand[Node]]
      val host = div(children.command <-- cmdBus.events)
      mount(host)
      cmdBus.emit(CollectionCommand.Append(a))
      external.insertBefore(x1, referenceChild = a)
      external.insertAfter(x2, referenceChild = a)

      def logIntruder(name: String)(intruder: dom.Node): Unit = {
        log += s"$name:${intruder.textContent}:inPlace=${intruder.parentNode eq host.ref}"
      }
      val first: dom.Node => Unit = logIntruder("first")
      val second: dom.Node => Unit = logIntruder("second")
      DomApi.untrackedNodeAlerts.register(first)
      DomApi.untrackedNodeAlerts.register(second)
      try {
        cmdBus.emit(CollectionCommand.RemoveAll)
      } finally {
        DomApi.untrackedNodeAlerts.unregister(first)
        DomApi.untrackedNodeAlerts.unregister(second)
      }

      assert(log.toList == List(
        "first:X1:inPlace=true",
        "second:X1:inPlace=true",
        "first:X2:inPlace=true",
        "second:X2:inPlace=true"
      ))
      expectNode(div.of(sentinel, sentinel))
    }
  }

  it("an unregistered callback is not called anymore, and unregistering an unknown callback throws") {
    withoutIntruderCallbacks {
      val reported = mutable.Buffer[dom.Node]()
      val callback: dom.Node => Unit = reported += _
      val a = span("a")
      val items = Var(List[HtmlElement](a))
      mount(div(children <-- items.signal))
      val x = foreignEl("div", "X")
      external.insertBefore(x, referenceChild = a)

      DomApi.untrackedNodeAlerts.register(callback)
      items.set(Nil) // the diff walks over the head intruder
      assert(reported.toList == List(x))

      DomApi.untrackedNodeAlerts.unregister(callback)
      items.set(List(a))
      assert(reported.toList == List(x)) // no new reports

      val err = intercept[Exception] {
        DomApi.untrackedNodeAlerts.unregister(callback)
      }
      assert(err.getMessage.contains("not currently registered as `untracked node` callback"))
    }
  }

  it("untrackedNodeDomErrorCallback reports intruders as DomError-s of kind UntrackedNode") {
    withoutIntruderCallbacks {
      val a = span("a")
      val items = Var(List[HtmlElement](a))
      mount(mainTag(children <-- items.signal))
      external.insertBefore(foreignEl("div", "X"), referenceChild = a)

      DomApi.untrackedNodeAlerts.register(DomApi.untrackedNodeDomErrorCallback)
      try {
        withCollectedAirstreamErrors { errors =>
          items.set(Nil)
          assert(errors.map(_.getMessage).toList == List(
            "UntrackedNode: Found unexpected node not tracked by Laminar in an inserter in `main`: `div`"
          ))
        }
      } finally {
        DomApi.untrackedNodeAlerts.unregister(DomApi.untrackedNodeDomErrorCallback)
      }
    }
  }

  it("a callback can filter intruders, e.g. to ignore a page translator's wrappers") {
    withoutIntruderCallbacks {
      val reported = mutable.Buffer[dom.Node]()
      val callback: dom.Node => Unit = { intruder =>
        if (intruder.nodeName != "FONT") {
          reported += intruder
        }
      }
      val a = span("a")
      val items = Var(List[HtmlElement](a))
      mount(div(children <-- items.signal))
      val translated = foreignEl("font", "translated")
      val x = foreignEl("div", "X")
      external.insertBefore(translated, referenceChild = a)
      external.insertBefore(x, referenceChild = a)

      DomApi.untrackedNodeAlerts.register(callback)
      try {
        items.set(Nil)
      } finally {
        DomApi.untrackedNodeAlerts.unregister(callback)
      }
      assert(reported.toList == List(x))
    }
  }

  it("a callback may remove the intruder itself, on a `children <--` update and on a teardown") {
    withoutIntruderCallbacks {
      val tracker = createEventTracker()
      val a = tracker.createSpan("a")
      val b = tracker.createSpan("b")
      val c = tracker.createSpan("c")
      val d = tracker.createSpan("d")
      tracker.clear()
      val x1 = foreignEl("div", "X1")
      val x2 = foreignEl("div", "X2")
      val reported = mutable.Buffer[dom.Node]()
      val callback: dom.Node => Unit = { intruder =>
        reported += intruder
        intruder.parentNode.removeChild(intruder)
      }
      val items = Var(List[HtmlElement](a, b))
      val cmdBus = new EventBus[CollectionCommand[Node]]
      mount(div(
        div(children <-- items.signal),
        div(children.command <-- cmdBus.events)
      ))
      cmdBus.emit(CollectionCommand.Append(c))
      cmdBus.emit(CollectionCommand.Append(d))
      external.insertBefore(x1, referenceChild = b)
      external.insertBefore(x2, referenceChild = d)
      tracker.assertEvents(
        _.mounted("a"),
        _.mounted("b"),
        _.mounted("c"),
        _.mounted("d")
      ).clear()

      DomApi.untrackedNodeAlerts.register(callback)
      try {
        withClue("`children <--` update: the walk continues past the removed intruder:") {
          items.set(Nil)
          assert(reported.toList == List(x1))
          tracker.assertEvents(
            _.unmounted("a"),
            _.unmounted("b")
          ).clear()
          reported.clear()
        }

        withClue("teardown: the walk continues past the removed intruder, with no DOM errors:") {
          withCollectedAirstreamErrors { errors =>
            cmdBus.emit(CollectionCommand.RemoveAll)
            assert(errors.isEmpty)
          }
          assert(reported.toList == List(x2))
          tracker.assertEvents(
            _.unmounted("c"),
            _.unmounted("d")
          ).clear()
        }
      } finally {
        DomApi.untrackedNodeAlerts.unregister(callback)
      }

      expectNode(div.of(
        div.of(sentinel, sentinel),
        div.of(sentinel, sentinel)
      ))
    }
  }

  it("a callback may unregister itself during a teardown, and the teardown still removes every intruder") {
    withoutIntruderCallbacks {
      val a = span("a")
      val x1 = foreignEl("div", "X1")
      val x2 = foreignEl("div", "X2")
      val reported = mutable.Buffer[dom.Node]()
      lazy val reportOnce: dom.Node => Unit = { intruder =>
        reported += intruder
        DomApi.untrackedNodeAlerts.unregister(reportOnce)
      }
      val cmdBus = new EventBus[CollectionCommand[Node]]
      mount(div(children.command <-- cmdBus.events))
      cmdBus.emit(CollectionCommand.Append(a))
      external.insertBefore(x1, referenceChild = a)
      external.insertAfter(x2, referenceChild = a)

      DomApi.untrackedNodeAlerts.register(reportOnce)
      withCollectedAirstreamErrors { errors =>
        cmdBus.emit(CollectionCommand.RemoveAll)
        assert(errors.isEmpty, errors.map(_.getMessage))
      }
      assert(reported.toList == List(x1))
      assert(DomApi.untrackedNodeAlerts.isEmpty)
      assert(x1.parentNode == null)
      assert(x2.parentNode == null)
      expectNode(div.of(sentinel, sentinel))
    }
  }
}
