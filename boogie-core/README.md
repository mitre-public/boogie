# Boogie Core

## Module overview
<p>This module defines the core set of navigation interfaces used throughout the Boogie software as well as a collection of 
utility classes for commonly encountered situations when working with navigation data.</p>

### Table of contents

1. [Navigation interfaces](#navigation-interfaces) - nav interface definitions and simple concrete implementations
1. [General utilities](#general-utilities) - pairwise/triples iteration/streams over/from collections, magnetic models, coordinate parsing
1. [Viterbi algorithm](#viterbi-algorithm) - easily extensible implementation of the Viterbi Algorithm 
1. [Procedure utilities](#procedure-utilities) - graphical procedure decorators, semantically queryable procedure decorators
1. [Validation utilities](#validation-utilities) - nav validation utilities (leg content, sequencing, nav element de-duplication)

## Quick Start

### North references

`Airport.courseReference()` retains the airport's declared `TRUE` or `MAGNETIC` reference.
An empty value means mixed or unspecified data, so use the individual course references.
`Leg.inboundCourse()`, `Leg.outboundCourse()`, `Leg.theta()`, and `Runway.course()` return a Boogie `Course`
that retains the published degrees and north reference.
For the true runway angle, use `runway.course().flatMap(Course::trueDegrees)`.

```java
Course published = Course.magnetic(125.0).withMagneticVariation(MagneticVariation.ofDegrees(12.0));
Leg leg = Leg.builder(PathTerminator.CF, 10).outboundCourse(published).build();
Optional<Double> trueCourse = leg.outboundCourse().flatMap(Course::trueDegrees);
Optional<Double> magneticCourse = leg.outboundCourse().flatMap(Course::magneticDegrees);
```

Use `Course.of(degrees, reference)` when the reference comes from data, or
`magnetic(degrees)` and `trueCourse(degrees)` when it is known at the call site.
`withMagneticVariation(variation)` makes both representations available. If the variation is unavailable,
the accessor for the other reference returns an empty value. `trueDegrees(supplier)` supports a contextual
fallback for consumers that can resolve the variation later. For theta, assembly starts with the published
navaid radial and uses the recommended navaid's variation when available.
When a source supplies both values, `Course.ofTrueAndMagnetic(trueDegrees, magneticDegrees)` preserves the published pair.

### Navigation interfaces

The core Boogie module defines the common set of interfaces used to describe common navigation data by the application. The general 
philosophy behind these interfaces has been to keep then *as thin as possible* allowing for extension as needed when new use cases 
arise. For now these interfaces include but won't be limited to those in the following table:

| Interface | Simple Immutable/Buildable Implementation                                                                                                    | Description |
|:----------|:---------------------------------------------------------------------------------------------------------------------------------------------|:------------|
| [Airport](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/Airport.java) | [Airport.Standard](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/model/Airport.java)       | The baseline airport definition is usable as a fix but provides its own name/region overrides and access to a collection of available runways. |
| [Runway](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/Runway.java) | [Runway.Standard](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/model/Runway.java)         | The runway implementation provides access to the arrival/departure end locations, a width + length (for bounding box computations) and a course + name. |
| [Fix](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/Fix.java) | [Fix.Standard](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/model/Fix.java)               | A fix represents a named location within a region, a magnetic variation (potentially published) but always a [modeled value](#magnetic-modeling), and potentially an elevation. Generally fixes *should* represent airports, waypoints, or navaids. |
| [Leg](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/Leg.java) | [Leg.Standard](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/model/Leg.java)               | The leg definition contains just the information required to fly the leg as an aircraft would and is reminiscent of the fields required by its 424 coding. The leg additionally contains a few boolean values for indicating the type of leg (e.g. flyover, holding, initial fix, intermediate approach fix, or final approach course fix. |
| [Transition](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/Transition.java) | [Transition.Standard](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/model/Transition.java) | Transitions represent a linear sequence of legs within a larger procedure and are associated with both a [transition type](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/TransitionType.java) and [procedure type](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/ProcedureType.java) as well as an optional identifier. |
| [Procedure](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/Procedure.java) | [Procedure.Standard](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/model/Procedure.java)   | Procedures represent collections of transitions and on top of providing naming information also provide high level [required navigation equipage](https://github.com/mitre-tdp/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/RequiredNavigationEquipage.java). |

Generally speaking all current and future implementations of (or additions to) these should live in the [org.mitre.tdp.boogie]((https://github.com/mitre-public/boogie/tree/main/boogie-core/src/main/java/org/mitre/tdp/boogie)) 
package and all implementations should be <b>*immutable, buildable, and serializable*</b>.

### General Utilities

At a high-level Boogie provides a small collection of generally-useful utilities for working with navigation (particularly 
procedure and leg data) which can be re-used in a relatively straightforward fashion.

#### Pairwise and triples collection iteration

Due to the fact that most legs in procedures are considered sequentially as pairs (e.g. RF/TF - need to know the terminating fix 
of the previous leg to understand the path) and occasionally for certain leg combinations triples, boogie provides pre-canned 
iterator classes for enumerating collections in that way. See:

1. [Iterators](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/util/Iterators.java)
1. [Streams](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/util/Streams.java)

```java
List<Leg> legs = ...;

BiConsumer<Leg, Leg> pairwiseLegConsumer = ...;

// enumerate the list applying the consumer to consecutive elements
Iterators.pairwise(legs, pairwiseLegConsumer);

// alternatively turn it into a pairwise stream of elements
Stream<Pair<Leg, Leg>> pairStream = Streams.pairwise(legs);
```

The `Iterators` interface also provides methods for `fastSlow` iteration of lists given provided element predicates e.g.

```java
Predicate<Leg> isTf = leg -> PathTerminator.TF.equals(leg.pathTerminator());

// between may be empty if TFs are sequential
TriPredicate<Leg, Leg, List<Leg>> legConsumer = (first, last, between) -> ...;

Iterators.fastSlow(legs, isTf, legConsumer);
```

as well as additional ones where the open/close criteria may be different. Taken all-together these provide a convenient set of 
methods for iterating through collections of navigation elements, particularly legs.

### Viterbi algorithm

All source code lives within the [org.mitre.tdp.boogie.viterbi](https://github.com/mitre-public/boogie/tree/main/boogie-core/src/main/java/org/mitre/tdp/boogie/viterbi) 
package with the main entrypoint being via the [ViterbiTagger](https://github.com/mitre-public/boogie/tree/main/boogie-core/src/main/java/org/mitre/tdp/boogie/viterbi/ViterbiTagger.java).

**Note**: more holistic documentation for the tagger and how it works is a WIP.

### Procedure utilities
 
Boogie (core) provides a pair of patterns for accessing and working with procedures more sensibly - these are:

1. [QueryableProcedure](https://github.com/mitre-tdp/boogie/blob/main/boogie-public/src/main/java/org/mitre/tdp/boogie/model/QueryableProcedure.java)
1. [ProcedureGraph](https://github.com/mitre-tdp/boogie/blob/main/boogie-public/src/main/java/org/mitre/tdp/boogie/model/ProcedureGraph.java)

Both are simple decorators for `Procedure` implementing classes which implement `Procedure` themselves. There are others decorators 
introduced in downstream modules but the general programmatic way to use these is something like (taking for example with the 
HOBTT2 procedure shown below):

![HOBTT2 procedure](docs/hobtt2-1.png)
![HOBTT2 procedure](docs/hobtt2-2.png)

```java
Procedure hobtt2 = ...;

QueryableProcedure queryable = ProcedureFactory.newQueryableProcedure(hobtt2);
ProcedureGraph graph = ProcedureFactory.newProcedureGraph(hobtt2);

Leg ennttIF = queryable.firstLegOfTransition("ENNTT");
Leg keavyFM = queryable.lastLegOfTransition("RW28");

// we know from the plate there is only one - there can be multiple depending on procedure geometry (though generally there will 
// only be one) 
List<Leg> pathBetween = graph.pathsBetween(ennttIF, keavyFM).get(0);

// applying a simple string transform would return something like...
Function<Leg, String> legFormatter = leg -> ...;
String legSequence = pathBetween.stream().map(legFormatter).collect(Collectors.joining("->"));

assertEquals("ENNTT:IF->GONDR:TF->SMAWG:TF->SMAWG:IF->HOBTT:TF->ENSLL:TF->ENSLL:IF->RAIIN:TF->KLOWD:TF->SWEPT:TF->KYMMY:TF->KEAVY:TF->KEAVY:FM", legSequence);
```

### Validation utilities

On top of the model interfaces Boogie provides access to a few relatively simple validation functions for [Leg implementations](https://github.com/mitre-public/boogie/blob/main/boogie-core/src/main/java/org/mitre/tdp/boogie/validate/PathTerminatorBasedLegValidator.java)   
or sequences of legs.

```java
Collection<? extends Leg> allLegs = ...;

// predicate which inspects the expected fields for each leg based on its PathTerminator and returns true if all 
// that are expected are present, otherwise false
PathTerminatorBasedLegValidator validator = new PathTerminatorBasedLegValidator();

Collection<Leg> validLegs = allLegs.stream().filter(validator).collect(Collectors.toList());

List<? extends Leg> shouldBeSequentialLegs = ...;

// throws exceptions if any of the legs are out of order in terms of their sequence number
EnforceSequentiallyOrderedLegs.INSTANCE.accept(shouldBeSequentialLegs); 
```

Additionally provided are utilities for electing unique records when multiple sources of data may have produced a copy of the 
same record (e.g. the HOBTT2 STAR into KATL from LIDO <i>and</i> CIFP). There are standard ways to match up similar instances of 
the same record across these source and so Boogie provides a straightforward API to de-duplicate them.

```java 
UnaryOperator<Collection<Procedure>> procedureElector = RecordElectorFactory.newUniqueProcedureElector();

// default implementations throw exceptions if multiples are present
Collection<Procedure> uniqueProcedures = procedureElector.apply(myMultiSourceProcedureCollection);

// but the exception throwing can be overridden with a supplied elector function
Function<List<Procedure>, Procedure> myDumbProcedureElector = procedures -> procedures.get(0);
 
UnaryOperator<Collection<Procedure>> procedureElector = RecordElectorFactory.newUniqueProcedureElector(myDumbProcedureElector);
```
