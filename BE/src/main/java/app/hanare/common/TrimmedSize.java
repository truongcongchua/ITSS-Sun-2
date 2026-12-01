package app.hanare.common;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Như {@code @Size} nhưng đo độ dài SAU KHI cắt khoảng trắng đầu/cuối (chuỗi chỉ gồm khoảng trắng, hay {@code " ab "} khi
 * tối thiểu là 3, đều bị từ chối). {@code null} hợp lệ — kết hợp {@code @NotNull} khi bắt buộc. Service vẫn {@code trim()} khi lưu,
 * nên giá trị được kiểm chính là giá trị được lưu (T-02).
 */
@Documented
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TrimmedSize.Validator.class)
public @interface TrimmedSize {

	int min() default 0;

	int max() default Integer.MAX_VALUE;

	String message() default "Độ dài phải từ {min} đến {max} ký tự (không tính khoảng trắng đầu/cuối).";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<TrimmedSize, CharSequence> {

		private int min;
		private int max;

		@Override
		public void initialize(TrimmedSize annotation) {
			this.min = annotation.min();
			this.max = annotation.max();
		}

		@Override
		public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
			if (value == null) {
				return true;
			}
			int length = visible(value.toString()).length();
			return length >= min && length <= max;
		}

		/** Cắt đầu/cuối mọi ký tự không nhìn thấy (kể cả U+00A0, U+200B — {@code strip()} không coi là khoảng trắng). */
		private static String visible(String s) {
			int start = 0;
			int end = s.length();
			while (start < end && invisible(s.codePointAt(start))) {
				start += Character.charCount(s.codePointAt(start));
			}
			while (end > start && invisible(s.codePointBefore(end))) {
				end -= Character.charCount(s.codePointBefore(end));
			}
			return s.substring(start, end);
		}

		private static boolean invisible(int c) {
			return Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.isISOControl(c)
					|| Character.getType(c) == Character.FORMAT;
		}
	}
}
