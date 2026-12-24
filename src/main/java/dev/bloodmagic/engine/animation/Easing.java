package dev.bloodmagic.engine.animation;

/** Interpolation curves for animation keyframes. */
public enum Easing {
    LINEAR { public double apply(double t) { return t; } },
    EASE_IN { public double apply(double t) { return t * t; } },
    EASE_OUT { public double apply(double t) { return 1.0 - (1.0 - t) * (1.0 - t); } },
    EASE_IN_OUT {
        public double apply(double t) {
            return t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 2.0) / 2.0;
        }
    },
    SMOOTH_STEP { public double apply(double t) { return t * t * (3.0 - 2.0 * t); } };
    public abstract double apply(double progress);
}
