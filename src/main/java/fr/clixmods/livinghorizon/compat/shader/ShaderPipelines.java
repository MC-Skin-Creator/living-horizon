package fr.clixmods.livinghorizon.compat.shader;

import fr.clixmods.livinghorizon.compat.Links;

import java.util.ArrayList;
import java.util.List;

/**
 * The shader pipelines Living Horizon knows, in order: the first one installed is the one the
 * world is drawn through, {@link #NONE} when none is. Supporting a new one (Angelica, OptiFine)
 * is an adapter class and a line in {@link All#LIST}.
 */
public final class ShaderPipelines {
    private ShaderPipelines() {
    }

    /** No shader mod: no pack, ever. */
    static final ShaderPipeline NONE = new ShaderPipeline() {
        @Override
        public String name() {
            return "none";
        }

        @Override
        public String status() {
            return "no shader mod";
        }

        @Override
        public boolean installed() {
            return true;
        }

        @Override
        public boolean packOn() {
            return false;
        }
    };

    /** Made on first use, on the client only: a dedicated server never loads an adapter. */
    private static final class All {
        static final IrisShaderPipeline IRIS = new IrisShaderPipeline();
        static final ShaderPipeline[] LIST = {IRIS};
    }

    /** Iris (or Oculus), installed or not: what needs Iris's own classes there asks it. */
    public static IrisShaderPipeline iris() {
        return All.IRIS;
    }

    /** The pipeline the world is drawn through: the first installed, or {@link #NONE}. */
    static ShaderPipeline active() {
        return active(All.LIST);
    }

    /** Each adapter's line for {@code /livinghorizon lod}, in the list's order. */
    static List<Links.Report> reports() {
        List<Links.Report> reports = new ArrayList<>(All.LIST.length);
        for (ShaderPipeline pipeline : All.LIST) reports.add(new Links.Report(pipeline.name(), pipeline.status()));
        return reports;
    }

    // --- Without the game, for the tests -------------------------------------------------------

    static ShaderPipeline active(ShaderPipeline[] pipelines) {
        for (ShaderPipeline pipeline : pipelines) {
            if (pipeline.installed()) return pipeline;
        }
        return NONE;
    }
}
