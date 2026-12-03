package com.catticket.common.validation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidPerformanceFilterValidator implements ConstraintValidator<ValidPerformanceFilter, PerformanceFilterFields> {

	static final String DATE_ORDER = "DATE_ORDER";

	static final String CONFLICT = "CONFLICT";

	static final String INCOMPLETE = "INCOMPLETE";

	static final String RANGE = "RANGE";

	@Override
	public boolean isValid(PerformanceFilterFields filter, ConstraintValidatorContext context) {
		if (filter == null) {
			return true;
		}
		List<FieldReason> errors = new ArrayList<>();

		if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
			errors.add(new FieldReason("to", DATE_ORDER));
		}

		BigDecimal[] bounds = { filter.swLat(), filter.swLng(), filter.neLat(), filter.neLng() };
		String[] boundNames = { "swLat", "swLng", "neLat", "neLng" };
		int given = 0;
		for (BigDecimal b : bounds) {
			if (b != null) {
				given++;
			}
		}
		if (given > 0 && given < bounds.length) {
			for (int i = 0; i < bounds.length; i++) {
				if (bounds[i] == null) {
					errors.add(new FieldReason(boundNames[i], INCOMPLETE));
				}
			}
		}
		else if (given == bounds.length) {
			if (filter.swLat().compareTo(filter.neLat()) > 0) {
				errors.add(new FieldReason("neLat", RANGE));
			}
			if (filter.swLng().compareTo(filter.neLng()) > 0) {
				errors.add(new FieldReason("neLng", RANGE));
			}
		}

		// 区・地図の範囲・会場は同時に指定しない（P-04）。地図の範囲は一部だけでも「指定した」とみなす
		boolean hasDistrict = filter.district() != null && !filter.district().isEmpty();
		boolean hasBounds = given > 0;
		boolean hasVenue = filter.venueId() != null;
		int places = (hasDistrict ? 1 : 0) + (hasBounds ? 1 : 0) + (hasVenue ? 1 : 0);
		if (places >= 2) {
			if (hasDistrict) {
				errors.add(new FieldReason("district", CONFLICT));
			}
			if (hasBounds) {
				errors.add(new FieldReason("swLat", CONFLICT));
			}
			if (hasVenue) {
				errors.add(new FieldReason("venueId", CONFLICT));
			}
		}

		if (errors.isEmpty()) {
			return true;
		}
		context.disableDefaultConstraintViolation();
		for (FieldReason e : errors) {
			// message がそのまま errors[].reason になる（06 の 3.3）
			context.buildConstraintViolationWithTemplate(e.reason()).addPropertyNode(e.field()).addConstraintViolation();
		}
		return false;
	}

	private record FieldReason(String field, String reason) {
	}

}
