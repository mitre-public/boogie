package org.mitre.tdp.boogie;

import static java.util.Objects.requireNonNull;

import java.util.List;
import java.util.Objects;

import org.mitre.caasd.commons.Course;

/**
 * Minimum sector altitudes around a center fix.
 */
public interface Msa {

  static Standard.Builder builder() {
    return new Standard.Builder();
  }

  static <T> Record<T> record(T datum, Msa delegate) {
    return new Record<>(datum, delegate);
  }

  String centerFixIdentifier();

  boolean trueBearings();

  List<? extends Sector> sectors();

  void accept(Visitor visitor);

  interface Visitor {

    void visit(Standard standard);

    void visit(Record<?> record);
  }

  final class Standard implements Msa {

    private final String centerFixIdentifier;
    private final boolean trueBearings;
    private final List<Sector> sectors;

    private Standard(Builder builder) {
      this.centerFixIdentifier = requireNonNull(builder.centerFixIdentifier);
      this.trueBearings = builder.trueBearings;
      this.sectors = List.copyOf(builder.sectors);
    }

    @Override
    public String centerFixIdentifier() {
      return centerFixIdentifier;
    }

    @Override
    public boolean trueBearings() {
      return trueBearings;
    }

    @Override
    public List<Sector> sectors() {
      return sectors;
    }

    public Builder toBuilder() {
      return builder().centerFixIdentifier(centerFixIdentifier).trueBearings(trueBearings).sectors(sectors);
    }

    @Override
    public void accept(Visitor visitor) {
      visitor.visit(this);
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Standard other
          && trueBearings == other.trueBearings
          && centerFixIdentifier.equals(other.centerFixIdentifier)
          && sectors.equals(other.sectors);
    }

    @Override
    public int hashCode() {
      return Objects.hash(centerFixIdentifier, trueBearings, sectors);
    }

    public static final class Builder {

      private String centerFixIdentifier;
      private boolean trueBearings;
      private List<? extends Sector> sectors = List.of();

      private Builder() {
      }

      public Builder centerFixIdentifier(String centerFixIdentifier) {
        this.centerFixIdentifier = centerFixIdentifier;
        return this;
      }

      public Builder trueBearings(boolean trueBearings) {
        this.trueBearings = trueBearings;
        return this;
      }

      public Builder sectors(List<? extends Sector> sectors) {
        this.sectors = sectors;
        return this;
      }

      public Standard build() {
        return new Standard(this);
      }
    }
  }

  final class Record<T> implements Msa {

    private final T datum;
    private final Msa delegate;

    private Record(T datum, Msa delegate) {
      this.datum = requireNonNull(datum);
      this.delegate = requireNonNull(delegate);
    }

    public T datum() {
      return datum;
    }

    @Override
    public String centerFixIdentifier() {
      return delegate.centerFixIdentifier();
    }

    @Override
    public boolean trueBearings() {
      return delegate.trueBearings();
    }

    @Override
    public List<? extends Sector> sectors() {
      return delegate.sectors();
    }

    @Override
    public void accept(Visitor visitor) {
      visitor.visit(this);
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Record<?> other && datum.equals(other.datum) && delegate.equals(other.delegate);
    }

    @Override
    public int hashCode() {
      return Objects.hash(datum, delegate);
    }
  }

  /**
   * Bearings are true, clockwise in degrees to the center fix; equal begin/end bearings denote a full circle.
   * Altitude is feet MSL and radius is nautical miles.
   */
  interface Sector {

    Course sectorBearingBegin();

    Course sectorBearingEnd();

    int sectorAltitude();

    int sectorRadius();
  }

  record StandardSector(Course sectorBearingBegin, Course sectorBearingEnd, int sectorAltitude, int sectorRadius)
      implements Sector { }
}
