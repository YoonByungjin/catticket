package com.catticket.common.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * API-01・02 の条件の組み合わせ（03 の 4.1・8.1。06 の 3.3）。クラスに付け、誤りは項目ごとに返す。
 * <ul>
 * <li>{@code from} &gt; {@code to}: {@code to} に {@code DATE_ORDER}</li>
 * <li>区・地図の範囲・会場のうち2つ以上: 指定した項目ごとに {@code CONFLICT}（地図の範囲は {@code swLat}）</li>
 * <li>地図の範囲の4つの一部だけ: ないものに {@code INCOMPLETE}</li>
 * <li>南西 &gt; 北東: {@code neLat}・{@code neLng} に {@code RANGE}</li>
 * </ul>
 */
@Documented
@Constraint(validatedBy = ValidPerformanceFilterValidator.class)
@Target({ ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPerformanceFilter {

	// 項目ごとの理由は検査の中で決めるので、既定の文言は使わない
	String message() default "INVALID_VALUE";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
