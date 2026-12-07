package com.john3.coordinator.graph;

import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.Map;

/** 边条件表达式，使用 SpEL，如 #status == 'SUCCESS' */
@Component
public class ConditionEvaluator {

    private final SpelExpressionParser parser = new SpelExpressionParser();

    public boolean evaluate(String expression, Map<String, Object> variables) {
        if (expression == null || expression.isBlank()) return true;
        Expression expr = parser.parseExpression(expression);
        StandardEvaluationContext context = new StandardEvaluationContext();
        context.setVariables(variables);
        Boolean value = expr.getValue(context, Boolean.class);
        return Boolean.TRUE.equals(value);
    }
}
