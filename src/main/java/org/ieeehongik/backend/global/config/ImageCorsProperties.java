package org.ieeehongik.backend.global.config;

import java.net.URI;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.image-cors")
public record ImageCorsProperties(List<String> allowedOrigins) {
  public ImageCorsProperties {
    allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    for (String origin : allowedOrigins) {
      URI uri = URI.create(origin);
      boolean localHttp =
          "http".equals(uri.getScheme())
              && ("localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost()));
      if ((!"https".equals(uri.getScheme()) && !localHttp)
          || uri.getHost() == null
          || uri.getUserInfo() != null
          || uri.getQuery() != null
          || uri.getFragment() != null
          || (uri.getPath() != null && !uri.getPath().isEmpty())) {
        throw new IllegalArgumentException(
            "Image CORS origins must be exact HTTPS origins or local HTTP origins without paths");
      }
    }
  }
}
