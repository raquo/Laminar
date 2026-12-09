package com.raquo.laminar.api

import com.raquo.airstream.core.{Sink, Source}
import com.raquo.laminar.api.Implicits.{EventProcessorSyntaxFixType, SourceArrowSyntax, SourceSyntaxFixType}
import com.raquo.laminar.inserters._
import com.raquo.laminar.keys._
import com.raquo.laminar.modifiers._
import com.raquo.laminar.nodes._
import org.scalajs.dom

/** Laminar's implicit conversions, in four priority levels: this trait,
  * [[Implicits.LowPriorityImplicits]], [[Implicits.LowerPriorityImplicits]]
  * and [[Implicits.LowestPriorityImplicits]].
  * See notes/Implicits.md §1 for why each conversion is where it is.
  */
trait Implicits
extends ImplicitsPlatformSpecific
with Implicits.LowPriorityImplicits
with CompositeValueMapper.Implicits {

  // #TODO[Airstream] should probably provide this itself?
  /** Add --> methods to Observables */
  @inline implicit def arrowSyntax[A](source: Source[A]): SourceArrowSyntax[A] = {
    new SourceArrowSyntax(source)
  }

  //
  // -- Basic Laminar syntax --
  //

  /** Add [[EventProcessor]] methods (mapToValue / filter / preventDefault / etc.) to event props (e.g. onClick) */
  @inline implicit def eventPropToProcessor[Ev <: dom.Event](eventProp: EventProp[Ev]): EventProcessor[Ev, Ev] = {
    EventProcessor.empty(eventProp)
  }

  //
  // -- Methods to convert collections of Setter[El] to a single Setter[El] --
  //

  /** Combine a collection of [[Setter]]-s into a single [[Setter]] that applies them all. */
  // #Note: Scala 2 also needs this for inline `Array(...)` literals of non-setters,
  //  e.g. `div(Array("a", "b"))` (notes/Implicits.md §6.7).
  implicit def seqToSetter[Collection[_], El <: ReactiveElement.Base](
    setters: Collection[Setter[El]]
  )(implicit
    renderableColl: RenderableCollection[Collection]
  ): Setter[El] = {
    Setter { element =>
      renderableColl.foreach(setters)(_.apply(element))
    }
  }

  /** Create a binder that combines several binders */
  // This can only be implemented with significant caveats, I think. See https://gitter.im/Laminar_/Lobby?at=631a58b4cf6cfd27af7c96b4
  // implicit def seqToBinder[El <: ReactiveElement.Base](binders: collection.Seq[Binder[El]]): Binder[El] = {
  //   Binder[El] { ??? }
  // }

  // -- IDE helpers ---

  /** Add the `fixType` IDE helper method to Observables. See [[SourceSyntaxFixType]]. */
  @inline implicit def arrowSyntaxFixType[A](source: Source[A]): SourceSyntaxFixType[A] = {
    new SourceSyntaxFixType(source)
  }

  /** Add the `fixType` IDE helper method to event processors. See [[SourceSyntaxFixType]]. */
  @inline implicit def arrowSyntaxFixType[Ev <: dom.Event, V](processor: EventProcessor[Ev, V]): EventProcessorSyntaxFixType[Ev, V] = {
    new EventProcessorSyntaxFixType(processor)
  }

}

object Implicits {

  /** Some of these methods are redundant, but we need them for type inference to work. */

  class SourceArrowSyntax[A](private val source: Source[A]) extends AnyVal {

    def -->(sink: Sink[A]): Binder.Base = {
      Binder(ReactiveElement.bindSink(_, source.toObservable)(sink))
    }

    def -->(onNext: A => Unit): Binder.Base = {
      Binder(ReactiveElement.bindFn(_, source.toObservable)(onNext))
    }

    def -->(onNext: => Unit)(implicit evidence: UnitArrowsFeature): Binder.Base = {
      Binder(ReactiveElement.bindFn(_, source.toObservable)(_ => onNext))
    }

  }

  // -- IDE helpers --

  /** Problem:  `observableOfTuple --> { (a, b) => ... }` is valid Scala 3 syntax,
    *           but IntelliJ fails to infer the types of `a` and `b`.
    * Solution: `observableOfTuple.fixType --> { (a, b) => ... }` works exactly the
    *           same, except IntelliJ infers the types just fine.
    *
    * This is not limited to tuples, e.g. this works too:
    *
    * `signalOfOption.fixType --> { case Some(x) => ... }`.
    *
    * There is no other point to this helper. You can omit `.fixType`, and Scala
    * itself will compile and work fine. It's just a workaround for an IDE issue.
    */
  class SourceSyntaxFixType[A](private val source: Source[A]) extends AnyVal {

    @inline def fixType: SourceArrowSyntaxFixType[A] = new SourceArrowSyntaxFixType(source)
  }

  class SourceArrowSyntaxFixType[A](private val source: Source[A]) extends AnyVal {

    @inline def -->(onNext: A => Unit): Binder.Base = new SourceArrowSyntax(source) --> onNext
  }

  /** Same as [[SourceSyntaxFixType]], but for event processors, e.g.
    * `onClick.mapTo(aTuple).fixType --> { (a, b) => ... }`.
    */
  class EventProcessorSyntaxFixType[Ev <: dom.Event, V](private val processor: EventProcessor[Ev, V]) extends AnyVal {

    @inline def fixType: EventProcessorArrowSyntaxFixType[Ev, V] = new EventProcessorArrowSyntaxFixType(processor)
  }

  class EventProcessorArrowSyntaxFixType[Ev <: dom.Event, V](private val processor: EventProcessor[Ev, V]) extends AnyVal {

    @inline def -->(onNext: V => Unit): EventListener[Ev, V] = processor --> onNext
  }

  /** Ranks between [[Implicits.seqToSetter]] (Scala 2 finds them ambiguous in one trait)
    * and [[LowerPriorityImplicits.seqToModifier]] (IntelliJ 2026.3.1 can't choose between them
    * in one trait). See notes/Implicits.md §1.
    */
  trait LowPriorityImplicits extends LowerPriorityImplicits {

    /** Same as [[Implicits.seqToSetter]], but for invariant collections (e.g. `Array`)
      * whose element type is a Setter subtype, e.g. `Array[CompositeKeySetter[...]]`.
      */
    implicit def setterSubtypeSeqToSetter[Collection[_], S <: Setter[El], El <: ReactiveElement.Base](
      setters: Collection[S]
    )(implicit
      renderableColl: RenderableCollection[Collection]
    ): Setter[El] = {
      Setter { element =>
        renderableColl.foreach(setters)(_.apply(element))
      }
    }
  }

  /** Conversions to nodes and modifiers.
    *
    * #Note: These must stay in one trait: they win over each other by specificity,
    *  which a lower-priority trait would turn into ambiguity (notes/Implicits.md §1, §7.2).
    */
  trait LowerPriorityImplicits extends LowestPriorityImplicits {

    /** Convert primitive renderable values (strings, numbers, booleans, etc.) to text nodes */
    implicit def textToTextNode[A](value: A)(implicit r: RenderableText[A]): TextNode = {
      TextNode(value)(using r)
    }

    /** Convert a custom component to Laminar DOM node */
    implicit def componentToNode[A](component: A)(implicit r: RenderableNode[A]): ChildNode.Base = {
      r.asNode(component)
    }

    /** Create a modifier that applies each of the modifiers in a seq */
    implicit def seqToModifier[A, Collection[_], El <: ReactiveElement.Base](
      modifiers: Collection[A]
    )(implicit
      renderableColl: RenderableCollection[Collection], // Must come first, or Scala 2 can diverge in some edge cases (notes/Implicits.md §6.3).
      asModifier: A => Modifier[El]
    ): Modifier[El] = {
      Modifier(element => renderableColl.foreach(modifiers)(asModifier(_).apply(element)))
    }
  }

  /** Conversions to Inserter, for contexts that require one: `onMountInsert` and
    * Web Component slots. Elsewhere, cheaper conversions to Modifier win.
    *
    * #Note: These can't move to `object Inserter` (notes/Implicits.md §8.4).
    */
  trait LowestPriorityImplicits {

    // -- Specialized methods for onMountInsert and Web Component Slot.apply --

    /** This is only used for Web Component Slots, which require `Inserter & Slotted`.
      * Regular code uses higher-priority [[componentToNode]].
      */
    implicit def componentToInserter[Component](
      component: Component
    )(implicit
      r: RenderableNode[Component]
    ): SlottableChildInserter = {
      SlottableChildInserter.noSlotName(r.asNode(component))
    }

    /** This is only used when an Inserter is required for a collection of components:
      * when `onMountInsert`'s callback returns one, or when it's passed to Web Component
      * `Slot.apply`. Regular code uses higher-priority [[seqToModifier]].
      */
    implicit def componentSeqToInserter[Collection[_], Component](
      components: Collection[Component]
    )(implicit
      renderableColl: RenderableCollection[Collection],
      renderableNode: RenderableNode[Component]
    ): SlottableChildrenInserter = {
      SlottableChildrenInserter.noSlotName(components, renderableColl, renderableNode)
    }
  }

}
