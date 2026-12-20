package sayys.depthsupdate.core;

/** Marks chunks whose old-world deep fill and 1.12.2 cave pass have been finalized. */
public interface OldWorldConversionMarker {
    boolean depthsupdate$isConverted();

    void depthsupdate$setConverted(boolean converted);
}
