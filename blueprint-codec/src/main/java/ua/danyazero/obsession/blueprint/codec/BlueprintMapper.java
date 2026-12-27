package ua.danyazero.obsession.blueprint.codec;

import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamWriteConstraints;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.ErrorExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

final class BlueprintMapper {

    private static final int MAX_DEPTH = 1000;

    private BlueprintMapper() {
    }

    static JsonMapper create() {
        return JsonMapper.builder(factory())
                .addModule(new SimpleModule().addSerializer(ErrorExpression.class, new RefuseErrors()))
                .addMixIn(Expression.class, Mixins.ExpressionMixin.class)
                .addMixIn(Unit.class, Mixins.UnitMixin.class)
                .addMixIn(RuleScope.class, Mixins.RuleScopeMixin.class)
                .addMixIn(Target.class, Mixins.TargetMixin.class)
                .addMixIn(ListStage.class, Mixins.ListStageMixin.class)
                .addMixIn(ListKey.class, Mixins.ListKeyMixin.class)
                .addMixIn(TypeRef.class, Mixins.TypeRefMixin.class)
                .addMixIn(ParamType.class, Mixins.ParamTypeMixin.class)
                .changeDefaultVisibility(it -> it
                        .withVisibility(PropertyAccessor.ALL, Visibility.NONE)
                        .withVisibility(PropertyAccessor.FIELD, Visibility.ANY)
                )
                .enable(JsonWriteFeature.ESCAPE_NON_ASCII)
                .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .build();
    }

    static JsonMapper withoutPositions() {
        return create().rebuild()
                .addModule(new SimpleModule().addSerializer(Position.class, new IgnorePositions()))
                .build();
    }

    private static JsonFactory factory() {
        return JsonFactory.builder()
                .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(MAX_DEPTH).build())
                .streamWriteConstraints(StreamWriteConstraints.builder().maxNestingDepth(MAX_DEPTH).build())
                .build();
    }
}