// Licensed under the MIT License.
// See LICENSE file in the project root for details.

package com.appslandia.plum.tags;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.format.DateTimeParseException;

import com.appslandia.common.base.BoolFormatException;
import com.appslandia.common.utils.Arguments;
import com.appslandia.common.utils.ParseUtils;

/**
 *
 * @author Loc Ha
 *
 */
public class AttrValueUtils {

  public static String toString(Object value) throws RuntimeException {
    Arguments.notNull(value);

    if (value instanceof String str) {
      return str;
    }
    return value.toString();
  }

  public static Boolean toBoolOpt(Object value) throws BoolFormatException {
    Arguments.notNull(value);

    return switch (value) {
    case Boolean b -> b;
    case String str -> ParseUtils.parseBool(str);
    default -> null;
    };
  }

  public static Integer toIntOpt(Object value) throws NumberFormatException {
    Arguments.notNull(value);

    return switch (value) {
    case Integer i -> i;
    case Number num -> toIntNumber(num);
    case String str -> ParseUtils.parseInt(str);
    default -> null;
    };
  }

  private static Integer toIntNumber(Number num) {
    try {
      return switch (num) {
      case Byte b -> b.intValue();
      case Short s -> s.intValue();
      case Long l -> Math.toIntExact(l);
      case BigInteger bi -> bi.intValueExact();
      case BigDecimal bd -> bd.intValueExact();
      default -> null;
      };
    } catch (ArithmeticException ex) {
      throw invalidNumber("integer", num, ex);
    }
  }

  public static Long toLongOpt(Object value) throws NumberFormatException {
    Arguments.notNull(value);

    return switch (value) {
    case Long l -> l;
    case Number num -> toLongNumber(num);
    case String str -> ParseUtils.parseLong(str);
    default -> null;
    };
  }

  private static Long toLongNumber(Number num) {
    try {
      return switch (num) {
      case Byte b -> b.longValue();
      case Short s -> s.longValue();
      case Integer i -> i.longValue();
      case BigInteger bi -> bi.longValueExact();
      case BigDecimal bd -> bd.longValueExact();
      default -> null;
      };
    } catch (ArithmeticException ex) {
      throw invalidNumber("long", num, ex);
    }
  }

  public static Float toFloatOpt(Object value) throws NumberFormatException {
    Arguments.notNull(value);

    return switch (value) {
    case Float f -> f;
    case Number num -> num.floatValue();
    case String str -> ParseUtils.parseFloat(str);
    default -> null;
    };
  }

  public static Double toDoubleOpt(Object value) throws NumberFormatException {
    Arguments.notNull(value);

    return switch (value) {
    case Double d -> d;
    case Number num -> num.doubleValue();
    case String str -> ParseUtils.parseDouble(str);
    default -> null;
    };
  }

  private static NumberFormatException invalidNumber(String type, Number num, ArithmeticException cause) {
    var ex = new NumberFormatException("Invalid " + type + " value: " + num);
    ex.initCause(cause);
    return ex;
  }

  public static BigDecimal toDecimal(Object value) throws NumberFormatException {
    Arguments.notNull(value);

    return switch (value) {
    case BigDecimal bd -> bd;
    case Number num -> new BigDecimal(num.toString());
    case String str -> new BigDecimal(str);
    default -> null;
    };
  }

  // Enum

  public static <E extends Enum<E>> E toEnum(Object value, Class<E> type) throws IllegalArgumentException {
    Arguments.notNull(value);
    Arguments.notNull(type);
    if (type.isInstance(value)) {
      return type.cast(value);
    }
    if (value instanceof String str) {
      return ParseUtils.parseEnum(str, type);
    }
    return null;
  }

  public static LocalDate toLocalDate(Object value) throws DateTimeParseException {
    Arguments.notNull(value);

    return switch (value) {
    case LocalDate date -> date;
    case String str -> ParseUtils.parseLocalDate(str);
    default -> null;
    };
  }

  public static LocalTime toLocalTime(Object value) throws DateTimeParseException {
    Arguments.notNull(value);

    return switch (value) {
    case LocalTime time -> time;
    case String str -> ParseUtils.parseLocalTime(str);
    default -> null;
    };
  }

  public static LocalDateTime toLocalDateTime(Object value) throws DateTimeParseException {
    Arguments.notNull(value);

    return switch (value) {
    case LocalDateTime dateTime -> dateTime;
    case String str -> ParseUtils.parseLocalDateTime(str);
    default -> null;
    };
  }

  public static OffsetTime toOffsetTime(Object value) throws DateTimeParseException {
    Arguments.notNull(value);

    return switch (value) {
    case OffsetTime time -> time;
    case String str -> ParseUtils.parseOffsetTime(str);
    default -> null;
    };
  }

  public static OffsetDateTime toOffsetDateTime(Object value) throws DateTimeParseException {
    Arguments.notNull(value);

    return switch (value) {
    case OffsetDateTime dateTime -> dateTime;
    case String str -> ParseUtils.parseOffsetDateTime(str);
    default -> null;
    };
  }

  public static Instant toInstant(Object value) throws DateTimeParseException {
    Arguments.notNull(value);

    return switch (value) {
    case Instant instant -> instant;
    case String str -> Instant.parse(str);
    default -> null;
    };
  }

  public static Duration toDuration(Object value) throws DateTimeParseException {
    Arguments.notNull(value);

    return switch (value) {
    case Duration dur -> dur;
    case String str -> Duration.parse(str);
    default -> null;
    };
  }
}
