package eu.taldo.api.adapter.in.rest.vacancy.mapper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Named;

/**
 * The cursor of the vacancy listing: the offset where the next page starts, Base64url-encoded. The
 * contract promises an opaque cursor, so it can become a keyset cursor without breaking clients.
 */
@Log4j2
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OffsetCursor {

  @Named("toCursor")
  public static @Nullable String toCursor(@Nullable Long offset) {
    if (offset == null) {
      return null;
    }
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(offset.toString().getBytes(StandardCharsets.UTF_8));
  }

  /**
   * A cursor that cannot be read starts at the first page instead of failing the request: a
   * maintainer decision, so a stale cursor never blocks the dashboard.
   */
  @Named("toOffset")
  public static @Nullable Long toOffset(@Nullable String cursor) {
    if (cursor == null) {
      return null;
    }
    try {
      var offset =
          Long.parseLong(new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8));
      return offset < 0 ? null : offset;
    } catch (IllegalArgumentException e) {
      log.warn("Unreadable vacancy list cursor; starting at the first page");
      return null;
    }
  }
}
