# Boogie ARINC

## Module overview
<p>This module within the Boogie software project provides a set of configurable and extensible parsers for ARINC424 formatted data.</p>

## Quick start

### Parsing a 424 file

The simplest way to go from a raw 424 file to fully assembled Boogie model objects is `OneshotRecordParser`. It handles parsing, conversion, database construction, and assembly in a single call:
```java
try (FileInputStream fis = new FileInputStream("myArinc424File.dat")) {
    OneshotRecordParser.ClientRecords<Airport, Fix, Airway, Procedure, Airspace, Heliport> records =
        OneshotRecordParser.standard(ArincVersion.V19).assembleFrom(fis);

    Collection<Airport> airports = records.airports();
    Collection<Fix> fixes = records.fixes();
    Collection<Airway> airways = records.airways();
    Collection<Procedure> procedures = records.procedures();
    Collection<Airspace> firUirs = records.firUirs();
    Collection<Heliport> heliports = records.heliports();
}
```

`OneshotRecordParser.standard(ArincVersion)` uses the default Boogie implementations of all interfaces. If you need custom assembly strategies you can use the builder:
```java
OneshotRecordParser.builder(ArincVersion.V19)
    .airportStrategy(MyAirportAssemblyStrategy.INSTANCE)
    .procedureStrategy(MyProcedureAssemblyStrategy.INSTANCE)
    // ... other strategies
    .build();
```

As defined and implemented in Boogie, `ArincVersion.V19` tends to work reasonably well on most datasets whether they're of an older version or a more recent `V21`/`V22` version, as Boogie is more focused on the <i>structure</i> of the record (with lightweight field-level validation) than on the exact allowed content combinations therein.

#### Lower-level access

If you need direct access to the intermediate `ArincRecord` or typed model objects (e.g. to test a specific converter or build a custom pipeline), you can use `ArincRecordParser` and `ConvertingArincRecordConsumer` directly. `ArincRecordParser` operates on individual record strings, so you wire it to a file via a standard `BufferedReader`. Feed the consumer in file order so continuation records join their primaries (see [Continuation records](#continuation-records)):
```java
ArincRecordParser parser = ArincRecordParser.standard(ArincVersion.V19.specs());
ConvertingArincRecordConsumer consumer = ArincRecordConverterFactory.consumerForVersion(ArincVersion.V19);

try (BufferedReader reader = new BufferedReader(new FileReader("myArinc424File.dat"))) {
    reader.lines().map(parser::parse).flatMap(Optional::stream).forEach(consumer);
}

// consumer holds the intermediate typed collections before assembly
Collection<ArincAirport> arincAirports = consumer.arincAirports();
Collection<ArincProcedureLeg> procedureLegs = consumer.arincProcedureLegs(); // etc.
```

#### Quick notes on what <i>is</i> explicitly checked...

See the various [validator](https://github.com/mitre-tdp/boogie/blob/main/boogie-arinc/src/main/java/org/mitre/tdp/boogie/arinc/v18/AirportValidator.java) classes
within the V18 specification package. Most of them are lightweight and about what you would expect - the only heavier weight one is the ```ProcedureLegValidator``` which inspects both the
path terminator (TF, RF, AF, VA, etc.) and the field contents of the record to ensure the required information is present in the record to model how the leg should be flown (e.g. VA legs need
to have a valid specified min altitude and outbound course).

### Indexing in provided database implementations
The nature of most of the ARINC record types is to be referential towards other record types - take for example an ```ArincProcedureLeg``` record:
![Arinc Procedure Leg](arinc-procedure-leg-v18.png)

There are three key groupings of fields we care about in there (as taken from the TDP POJO model), namely:
```java
// Fix Identification Information
private final String fixIdentifier;
private final String fixIcaoRegion;
private final SectionCode fixSectionCode;
private final String fixSubSectionCode;

// Recommended Navaid Identification Information
private final String recommendedNavaidIdentifier;
private final String recommendedNavaidIcaoRegion;
private final SectionCode recommendedNavaidSectionCode;
private final String recommendedNavaidSubSectionCode;

// Center Fix Identification Information
private final String centerFixIdentifier;
private final String centerFixIcaoRegion;
private final SectionCode centerFixSectionCode;
private final String centerFixSubSectionCode;
```
These fields serve as references to other records within the ARINC 424 database file and can be used to uniquely identify them. In general for ```ArincProcedureLeg``` records these are pointers 
to either NDB/VHF Navaids, Enroute/Terminal Waypoints, Airports, or even Runways. As this information is generally nice to have on hand when working with procedure information (among others) Boogie 
provides a collection of easy-to-instantiate and pre-configured (and relatively simple) databases with the appropriate indexing for these records set-up.

```java
ArincFixDatabase arincFixDatabase = ArincDatabaseFactory.newFixDatabase(
        testV18Consumer.arincNdbNavaids(),
        testV18Consumer.arincVhfNavaids(),
        testV18Consumer.arincWaypoints(),
        testV18Consumer.arincAirports(),
        testV18Consumer.arincHoldingPatterns(),
        testV18Consumer.arincHeliports()
    );

// unique lookups (via) including the ICAO region in the query
Optional<ArincWaypoint> jmack = arincFixDatabase.waypoint("JMACK", "K6");
Optional<ArincNdbNavaid> dtw = arincFixDatabase.ndbNavaid("DTW", "K2");

// queries purely by ID (return value only when there is a single match)
Optional<ArincWaypoint> jmack = arincFixDatabase.waypoint("JMACK");  // etc. for other fix types

// queries for all matches
Collection<ArincWaypoint> l254 = arincFixDatabase.waypoints("JMACK", "DKUN1"); // etc. for other fix types

// the other common database instantiation is:
ArincTerminalAreaDatabase arincTerminalAreaDatabase = ArincDatabaseFactory.newTerminalAreaDatabase(
        testV18Consumer.arincAirports(),
        testV18Consumer.arincRunways(),
        testV18Consumer.arincLocalizerGlideSlopes(),
        testV18Consumer.arincNdbNavaids(),
        testV18Consumer.arincVhfNavaids(),
        testV18Consumer.arincWaypoints(),
        testV18Consumer.arincProcedureLegs(),
        testV18Consumer.arincGnssLandingSystems(),
        testV18Consumer.arincHelipads(), //no pads
        testV18Consumer.arincHeliports()
    );

// the above is an airport-indexed view of all of the listed argument data and is useful for common queries 
// about records which can be directly related to an airport
Optional<ArincLocalizerGlideSlope> rw13RLocalizerGlideSlope = arincTerminalAreaDatabase.primaryLocalizerGlideSlopeOf("KJFK", "RW13R");

Collection<ArincProcedureLeg> rober2Legs = arincTerminalAreaDatabase.legsForProcedure("KJFK", "ROBER2"); // etc.
```

Most of the database implementations under ```org.mitre.tdp.boogie.database``` provide similar collections of methods for accessing pre-indexed data. The ```ArincDatabaseFactory``` is the de facto 
entry point for creating most of these implementations. See the javadocs on them for further details around usage.

### Assembling Boogie-like records

Boogie-core provides a collection of interfaces for common navigational objects (e.g. Airways, Procedures, Fixes, etc.) as well as concrete model implementations for all of those interfaces. It's a 
common pattern to want to go from the parsed 424 data to assembled versions of these interfaces (i.e. for things like route expansion), to help with this Boogie provides a collection of assembly classes 
which can be used to construct concrete implementations of these models.

```java
// database implementations are used to dereference fixes, etc. as referenced in procedures and airways as part of the assembly process
ArincFixDatabase arincFixDatabase;
ArincTerminalAreaDatabase terminalDatabase;

// procedure legs are sequenced by transition and then composed into overall procedure records adding transition type (COMMON, ENROUTE, etc.) indicators
// as well as inferring high-level equipage categories (RNP, RNAV, CONV) - in approach procedures the Missed Approach portion of the final is split off 
// as a different transition within the approach procedure with TransitionType.MISSED
List<ArincProcedureLeg> allProcedureLegs;
List<ArincMsa> allMsas;
List<ArincTaa> allTaas;

// because the conversion to a procedure involves an aggregation step internally - the assembler must be applied to all the available legs at once;
// the MSAs and TAAs are indexed once, when the assembler is built
List<Procedure> procedures = ProcedureAssembler.standard(terminalDatabase, arincFixDatabase, allMsas, allTaas)
    .assemble(allProcedureLegs).toList();

// airway legs are sequenced by identifier and sequence number and split in accordance with the 424 airways sequencing logic
List<ArincAirwayLeg> allAirwayLegs;

// similar to the procedure assembler there is an internal aggregation and sequencing step - so the assembler must be applied to all available legs at once
List<Airway> airways = AirwayAssembler.standard(arincFixDatabase).apply(allAirwayLegs);

// airports are zipped together with their runways and potentially runway localizer information as composite records
List<ArincAirport> allAirports;

AirportAssembler airportAssembler = AirportAssembler.standard(terminalDatabase);

// airport assembly is an automated lookup of related record types (e.g. runways) and so can be applied to one airport at a time
List<Airport> airports = allAirports.stream().map(airportAssembler).toList();

// all of VHF/NDB navaids and waypoint records can be converted to implementations of Fix records in Boogie, carrying the
// magnetic variation that procedure and airway assembly use to convert magnetic courses to true
List<ArincVhfNavaid> allNdbNavaids;
List<ArincNdbNavaid> allVhfNavaids;
List<ArincWaypoint> allWaypoints;

// fix assembly is a straightforward transform of the input data models - and so can be applied to one fix-like type at a time
List<Fix> fixes = Stream.concat(allNdbNavaids.stream(), allVhfNavaids.stream(), allWaypoints.stream()).map(i -> FixAssembler.standard().assemble(i)).toList();
```

### MSA and TAA records

The full and NAV parsers for V18–V22 support airport and heliport MSA (`PS`/`HS`) and TAA (`PK`/`HK`) primary records.
TAA uses separate layouts for V18, V19–V20, and V21–V22. Choose the version matching the source: unlike most record types,
TAA field positions change between these versions. Sector altitudes are exposed in feet, radii in nautical miles, and bearings
in true degrees; `Msa.trueBearings()` and `Taa.trueBearings()` keep the record's magnetic/true indicator. TAA sectors also retain their procedure-turn requirement.

The oneshot parser exposes MSA and TAA through its assembled procedures. For a lower-level pipeline, get the source records
from `ConvertingArincRecordConsumer.snapshot()` and pass them to the procedure assembler's factory.

```java
ConvertedArincRecords parsed = consumer.snapshot();
List<Procedure> procedures = ProcedureAssembler.standard(terminalDatabase, arincFixDatabase,
        parsed.arincMsas(), parsed.arincTaas())
    .assemble(parsed.arincProcedureLegs())
    .toList();

for (Procedure procedure : procedures) {
    List<Msa> msas = procedure.msas();
    List<Taa> taas = procedure.taas();
    procedure.transitions().forEach(transition -> {
        Optional<Msa> msa = transition.msa();
        Optional<Taa> taa = transition.taa();
    });
}
```

The standard strategy builds `Msa.Standard` and `Taa.Standard` values. The `Msa.Record` and `Taa.Record` on each transition
preserve the corresponding ARINC record as `datum()`. Transitions expose these references as `Optional`s, with empty values
for missing or ambiguous matches. Procedure queries collect distinct references from their transitions.
Matching uses the source procedure's airport/heliport section, identifier and ICAO region. MSA matches the complete center-fix
reference and multiple code. TAA matches the IAF identifier, sector, approach identifier and any specified category/route qualifiers;
its pointer's ICAO/section fields are blank. References are resolved from the first leg of each transition. RF arc centers are
excluded. MSA references can occur on SIDs, STARs, and approaches; TAA references apply to approaches.

`assemble(legs, msas, taas)` requires all three collections; pass empty collections when the source has no MSA/TAA records.
Every `ProcedureAssemblyStrategy` implements `convertTransition(..., ArincMsa, ArincTaa)` to handle the resolved references.
`ConvertedArincRecords` and custom converter builders also require the MSA/TAA inputs.

This support covers primary records only. TAA continuations can contain additional sectors and are not assembled, so the returned
sector list may be incomplete when the source includes continuations. MSA parsing has been checked against local FAA and Lido
datasets; TAA tests use synthetic records positioned from the ARINC standards because those datasets contain no PK/HK examples.

### Assembling 424 into your own models

Tagging onto the above section - all of the `*Assembler` classes allow users to inject their own concrete sub-object construction 
methods into the assemblers. That is to say there are two constructor entry points into all of the assemblers - one which under 
the hood constructs the concrete `Boogie{Airway, Fix, Procedure, Runway, Leg, etc.}` implementations, and another which allows 
clients to inject their own construction logic.

```java
// database implementations are still needed as above to dereference the appropriate objects from the 424
ArincFixDatabase arincFixDatabase;
ArincTerminalAreaDatabase terminalDatabase;

// all parsed procedure legs
List<ArincProcedureLeg> procedureLegs = ...;

// my custom Arinc{Waypoint, Navaid, Runway, etc.} -> "implements Fix" conversions
FixAssemblyStrategy<MyCustomFix> customStrategy = new MyCustomFixStrategy<>();
FixAssembler<MyCustomFix> myCustomFixAssembler = FixAssembler.withStrategy(customStrategy);

// my composite procedure assembler with custom assembly logic
// to see how the Boogie ones work see ArincToBoogieConverterFactory, these are the default injected ones used in the previous section
ProcedureAssemblyStrategy<MyProcedure, MyTransition, MyLeg, MyCustomFix> customProcedureStrategy = new MyCustomProcedureStrategy();
ProcedureAssembler<MyProcedure> myCustomProcedureAssembler = ProcedureAssembler.withStrategy(
    terminalDatabase,
    arincFixDatabase,
    customStrategy,
    customProcedureStrategy,
    allMsas,
    allTaas
);

List<MyProcedure> procedures = myCustomProcedureAssembler.assemble(procedureLegs).toList();

// similarly overridable things exist for the Airway and Airport assemblers - and are conceptually identical to the procedure one 
// in terms of how they function
```   

## What is ARINC 424?
<p>
ARINC 424 is a data format primarily used to serialize navigation data and is generally the one used to package data before it is compressed and loaded in the FMS (flight management system) 
on board an aircraft. At a high level ARINC data consists of a variety of field definitions (usable/composable across record types) - e.g. latitude/longitude (fields) that are defined 
once but may be used in airport/navaid/waypoint/etc. records.

The idea is you compose some invariant set of fields together in an ordered sequence to form a full ARINC 424 record string - a la the below:
</p>

![Arinc Airway](arinc-airway-v18.png)

<p>
In the above, each of those traced out blocks has an associated number (e.g. 5.12, 5.13) which is a pointer to a specification for how that field should be interpreted within the ARINC ICD 
(typically) a PDF for the appropriate version of ARINC data.

Generally speaking the sequence of fields that make up a record are invariant across versions (with some known exceptions), and the set of available records is invariant in the sense that it
has <i>typically</i> (post V18) only been added to - and no record types have been removed. These record types are organized in a dictionary-like format based on their section/subsection. 
Each section acts as a high-level grouping with subsections within each section for specific kinds of records. As an example the set of high-level sections in ARINC as-of V18 are:

1. <b>A - Grid MORA</b> (Minimum Off-Route Altitude) 
2. <b>D - Navaid</b> (NDB, VHF) 
3. <b>E - Enroute</b> (Airways, Enroute Waypoints, Enroute Communications, etc.)
4. <b>H - Heliport</b> (Heliports, Helo SID/STAR/Approaches, etc.)
5. <b>T - Tables</b> (Cruising Tables, Geographical Reference Tables, etc.)
6. <b>R - Company Routes</b> (would need vendor-specific ARINC 424 data to see - not in general publications of things like LIDO/CIFP)
7. <b>P - Airport</b> (Airports, SID/STAR/Approaches, Terminal Waypoints, Runways, Gates, etc.)
8. <b>U - Airspace</b> (Restricted Airspaces, Controlled Airspaces, FIRs (Flight Information Regions), etc.)
</p>
<p>
These sections help categorize and organize data within an ARINC file - and the section/subsection can be used in conjunction with an identifier and an ICAO region (e.g. K2, etc.) to uniquely 
identify certain record types within the database (e.g. airports, waypoints, navaids).
</p>

## Current capabilities

Given the above, Boogie provides collections of these field-level specs pre-implemented with some tooling on top for composing them together as "records" and then applying those record-level 
specifications to input ARINC 424 strings to produce semi-structured content (things that look like maps). Boogie also provides converters for taking that generated semi-structured content 
and turning it into proper java data models (which should look almost identical to the ARINC 424 record definitions). These converters should work across versions so long as the layout of the 
424 records haven't changed. 

The current set of java POJO conversions are based on the V18 record <i>format</i> and primarily care about the field sequence within the records. On the whole they are generally less particular 
about the specific contents of any field and should therefore be valid targets for data from any of the following versions and record types (i.e. the extracted content of a field may change - but 
since the <i>structure</i> of the records has remained consistent the java POJOs have valid landing grounds for that info).

| Version | Airport (PA) | Runway (PG) | Loc/GlideSlope (PI, HI) | NDB Navaid (DB, PN) | VHF Navaid (D) | Waypoints (EA, PC, HC) | ProcedureLegs (PD, PE, PF, HD, HE, HF) | Airways (ER) | Airspace (UR, UC) | Heliports (HA) | Helipads (PH, HH) |
|:-------:|:------------:|:-----------:|:-----------------------:|:-------------------:|:--------------:|:----------------------:|:--------------------------------------:|:------------:|:-----------------:|:---------------|:-----------------:|
| 18      |y             |y            |y                        |y                    |y               |y                       |y                                       |y             |y                  |y               |n                  |
| 19a     |y             |y            |y                        |y                    |y               |y                       |y                                       |y             |y                  |y               |n                  |
| 20      |y             |y            |y                        |y                    |y               |y                       |y                                       |y             |y                  |y               |n                  |
| 21      |y             |y            |y                        |y                    |y               |y                       |y                                       |y             |y                  |y               |y                  |
| 22      |y             |y            |y                        |y                    |y               |y                       |y                                       |y             |y                  |y               |y                  |
      
It should be noted that the above *is not* a complete parsing of all of the available record types within the 424 spec - and is instead a focused (high value) subset for general use in aviation 
research.

We'll go over how all of this is implemented in a later section of this README - but for now it should suffice to say this module supports standard <i>structured</i> parsing for multiple ARINC424 
versions and a subset of the record types within those versions as above.

While the ARINC data models themselves (in the raw data) don't contain version indicators there are key <i>features</i> of the data in those models that can tip consumers off about which
version of the data they're working with downstream of the more robust parsing and lightweight field-level validation Boogie provides. These are:

1. From <b>18 -> 19a</b>: multiple new routeTypeQualifier values were added for approach types (e.g. F, H, I, etc.).
2. From <b>19a -> 21</b>: routeTypeQualifiers became allowed on SID/STAR records as opposed to only Approach records in previous versions.
3. From <b>21+</b> the route qualifiers were expanded and had schema breaking changes. IN addition heliports became first-class parent objects with chilren pads. This also resolved issues with referencing pads in procedures.

<i>Most</i> ARINC data (we have in MITRE) is <i>allegedly</i> V18 or V22 - however in actuality a lot of our data providers have taken a degree of liberty with their interpretations of what that 
means over the years (even though there is <i>very</i> good documentation around what should be in that data). The most notable exception is CIFP - who uses the updated qualifiers 
(from 19a) on Approach records (and the updated approach naming conventions - i.e. RNP approaches start with an H) as part of their standard publication even though it claims to be published 
as V18.

## Deeper dives
Hopefully the Quick start was able to get you up and running relatively easily - however if you need to do more with the library this section is here to help.

### Adding supported record types
If you find that the currently supported set of record parsers doesn't meet your needs this section will cover how to extend the API for new record types.

#### The RecordSpec
The high level abstraction for defining a record specification in Boogie is the [RecordSpec](https://github.com/mitre-tdp/boogie/blob/main/boogie-arinc/src/main/java/org/mitre/tdp/boogie/arinc/RecordSpec.java).
These specifications define an ordered sequence of named fields within a high-level ARINC record. Each specification supplies its immutable list of record discriminators to the `RecordSpec` constructor; those discriminators are the sole source of truth for deciding whether the specification applies to a raw record.

[ArincRecordParser](https://github.com/mitre-tdp/boogie/blob/main/boogie-arinc/src/main/java/org/mitre/tdp/boogie/arinc/ArincRecordParser.java) implementations are configured with 
a collection of record specifications (which don't need to cover all possible record types within a file). These specs are used to convert the raw record strings to semi-structured [ArincRecord](https://github.com/mitre-tdp/boogie/blob/main/boogie-arinc/src/main/java/org/mitre/tdp/boogie/arinc/ArincRecord.java) 
objects. This approach tends to work well as people often don't care about every record type (see TDP) and only having to implement parsing for a subset of records of interest is convenient.

#### Field specifications

The above RecordSpecs are composed of sequences of well-defined ARINC field specifications. As a rule of thumb most of the field-level specifications try to be robust to potentially bad input data 
and generally return nothing when the input value doesn't meet the spec's expectations. While there is value in expressing specific errors when field contents break the specification it's generally 
the case that <i>most</i> input data sources take enough liberties with standard specs that your parser is more likely to blow up than not if you're overly particular.

As such Boogie has generally chosen to fast-reject bad inputs fields - returning empty optionals when specific parsers are applied to out-of-spec data - and then layering on more advanced logic to 
accept/reject the more structured/parsed record contents using the more advanced rules based on compositions of fields being present (e.g. using PathTerminator types to push expectations on which leg 
fields must be present for a record to be considered "valid").

In general the requirements for adding a new field specification to the library are in the [FieldSpec](https://github.com/mitre-tdp/boogie/blob/main/boogie-arinc/src/main/java/org/mitre/tdp/boogie/arinc/FieldSpec.java) 
interface but re-iterated here are:

1. The code of the field's specification in the appropriate ARINC ICD.
2. The length of the field in a standard record (e.g. 4, 10, etc. characters).
3. An implementation for converting the string (containing the subsection of the raw record representing that field) to the appropriate "parsed" output type.

Once you have the above specified you can simply add it to the required/appropriate higher-level record specification.

#### Rules of thumb

Ideally most record/field specifications should automatically reject data that aren't to spec. Most of the publicly available 424 data out there *isn't* exactly to spec and so it's important 
parsers converting the raw records -> semi-structured data are robust to potentially bad/non-standard input. Note that we are fairly permissive about what is optional, but some items that the primary
use case for is to navigate-to .... we require coordiantes in parsing. So runways without coordiantes get dropped in parsing.


## True and magnetic references

Assembled courses are true north (see the boogie-core README). The parsed records keep the published value as an
`ArincCourse`, its degrees plus `TRUE` or `MAGNETIC`, and the assemblers convert it once.

The standard assemblers retain an airport's magnetic/true indicator in `Airport.courseReference()`:
`T` becomes `TRUE`, `M` becomes `MAGNETIC`, and a blank indicator remains empty (mixed or unspecified).
This declaration is distinct from `T0000` in variation/declination fields, which denotes a true-oriented
reference and converts with zero variation rather than a modeled one.

Runway bearings and procedure outbound courses ending in `T` are parsed in whole true degrees
(`151T` means 151 degrees true; `1510` means 151.0 degrees before applying the airport declaration).
An airport or heliport marked `T` supplies the true reference for its unsuffixed runway/procedure courses.
An explicit trailing `T` is preserved even when the parent is magnetic, mixed, or unavailable.
Custom record builders can use `ArincCourse.parse(record, fieldName)` to read a supported course field.

For V20 through V22, the text parser also reads procedure design variation from SID, STAR, and approach primary
extensions; `T0000` identifies a true-north procedure or leg. The consumer joins each extension to the leg it follows, as
`ArincProcedureLeg.procedureDesignVariation()`, so the assembler needs nothing extra.

For every version, the text parser also reads an approach's Procedure Data Continuation (application type `W`, 424 section
4.1.9.5), which the consumer joins to the final approach fix leg as `ArincProcedureLeg.levelsOfService()`. The assembled final
approach `Transition` carries it as a sealed `LevelsOfService`, by the kind of approach:

- `RnpApch` (e.g. RNAV (GPS)): the authorized lines of minima as published (`LPV`, `LPV200`, `LP`, `LNAV/VNAV`, `LNAV`), plus the
  remote altimeter (5.308) and Baro-VNAV not authorized (5.155) flags, which restrict LNAV/VNAV.
- `RnpAr`: the authorized RNP values in nm, least restrictive first.

Levels of service that are not authorized are left out. An approach with one final per aircraft category has levels of service on
each final.

### Continuation records

A continuation record repeats its primary record's columns up to the continuation record number (column 39 for procedures,
column 22 for airports, terminal and enroute waypoints, runways, localizers and navaids). `ArincContinuations` reads that key from
the raw text, without parsing. `ConvertingArincRecordConsumer` expects records in file order, where each continuation directly
follows its primary: it converts the primary and its continuations together, and converts on its own any continuation the
primary's model doesn't carry (such as airport primary extensions). If your records are not in file order, group them by
`ArincContinuations.groupKey(rawRecord)` and sort each group by `ArincContinuations.continuationNumber(rawRecord)` first.

A magnetic course converts with the first variation available, in this order:

| Course | Variation |
|---|---|
| Procedure leg outbound course, and an RF leg's inbound course | procedure design variation, then the recommended navaid's, then the airport's, then the leg's fix's |
| Procedure leg theta (cols 63-66) | the recommended navaid's |
| MSA and TAA sector bearings | procedure design variation, then the airport's |
| Runway bearing | the airport's, else the model at the runway end; a bearing derived from the runway ends is already true |
| Airway inbound and outbound courses | the leg's fix's |

On an RF leg, cols 63-66 hold the inbound tangential track, not a theta, so it becomes `Leg.inboundCourse()`.
If no variation in the list is available, the procedure or airway is logged and skipped.MSA and TAA sector bearings retain the record's declared reference.
