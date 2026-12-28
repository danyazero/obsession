package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.blueprint.EditStepKind;
import ua.danyazero.obsession.blueprint.ListChangeKind;
import ua.danyazero.obsession.blueprint.ListReadKind;
import ua.danyazero.obsession.blueprint.ListStepKind;
import ua.danyazero.obsession.blueprint.QueryStepKind;
import ua.danyazero.obsession.blueprint.QueryUseKind;
import ua.danyazero.obsession.blueprint.RefActionKind;
import ua.danyazero.obsession.blueprint.RefFacet;

import javax.lang.model.element.*;
import java.util.Optional;

record Marker<K extends Enum<K>>(String annotation, Class<K> kinds) {

    static final Marker<ListStepKind> LIST_STEP = new Marker<>("ua.danyazero.obsession.api.list.ListStep", ListStepKind.class);
    static final Marker<ListReadKind> LIST_READ = new Marker<>("ua.danyazero.obsession.api.list.ListReads", ListReadKind.class);
    static final Marker<ListChangeKind> LIST_CHANGE = new Marker<>("ua.danyazero.obsession.api.list.ListChanges", ListChangeKind.class);
    static final Marker<EditStepKind> EDIT_STEP = new Marker<>("ua.danyazero.obsession.api.list.EditStep", EditStepKind.class);
    static final Marker<RefFacet> REF_READ = new Marker<>("ua.danyazero.obsession.api.list.RefReads", RefFacet.class);
    static final Marker<RefActionKind> REF_ACTION = new Marker<>("ua.danyazero.obsession.api.list.RefActions", RefActionKind.class);
    static final Marker<QueryStepKind> QUERY_STEP = new Marker<>("ua.danyazero.obsession.api.query.QueryStep", QueryStepKind.class);
    static final Marker<QueryUseKind> QUERY_USE = new Marker<>("ua.danyazero.obsession.api.query.QueryUse", QueryUseKind.class);

    Optional<K> of(ExecutableElement method) {
        return method.getAnnotationMirrors().stream()
                .filter(this::isMarker)
                .findFirst()
                .map(this::kindOf);
    }

    boolean isOn(ExecutableElement method) {
        return of(method).isPresent();
    }

    boolean isOn(ExecutableElement method, K kind) {
        return of(method).filter(kind::equals).isPresent();
    }

    private K kindOf(AnnotationMirror marker) {
        var value = marker.getElementValues().values().iterator().next().getValue();
        if (!(value instanceof VariableElement constant)) {
            throw new IllegalStateException("The value of " + annotation + " is not an enum constant, but it is " + value);
        }

        return Enum.valueOf(kinds, constant.getSimpleName().toString());
    }

    private boolean isMarker(AnnotationMirror mirror) {
        return mirror.getAnnotationType().asElement() instanceof TypeElement type
               && type.getQualifiedName().contentEquals(annotation);
    }
}
