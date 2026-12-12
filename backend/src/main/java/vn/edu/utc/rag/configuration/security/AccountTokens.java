package vn.edu.utc.rag.configuration.security;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jwt.*;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.edu.utc.rag.exception.ApiException;

@Component
public class AccountTokens {
  private static final String ISSUER = "utc-rag-chatbot";
  public static final long TTL_SECONDS = 3600;
  private final byte[] key;

  public AccountTokens(@Value("${app.jwt-secret}") String secret) {
    key = secret.getBytes(StandardCharsets.UTF_8);
    if (key.length < 32) throw new IllegalArgumentException("JWT_SECRET needs at least 32 bytes.");
  }

  public String issue(UUID userId, int epoch) {
    Instant now = Instant.now();
    var claims = new JWTClaimsSet.Builder()
        .issuer(ISSUER).subject(userId.toString()).claim("epoch", epoch)
        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(TTL_SECONDS))).build();
    var token = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
    try {
      token.sign(new MACSigner(key));
      return token.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException("Could not sign access token.", e);
    }
  }

  public Access.Account verify(String value) {
    try {
      var token = SignedJWT.parse(value);
      if (!JWSAlgorithm.HS256.equals(token.getHeader().getAlgorithm())
          || !token.verify(new MACVerifier(key))) throw invalid();
      var claims = token.getJWTClaimsSet();
      if (!ISSUER.equals(claims.getIssuer()) || claims.getExpirationTime() == null
          || !claims.getExpirationTime().toInstant().isAfter(Instant.now())
          || claims.getSubject() == null || claims.getIntegerClaim("epoch") == null)
        throw invalid();
      return new Access.Account(UUID.fromString(claims.getSubject()), claims.getIntegerClaim("epoch"));
    } catch (ParseException | JOSEException | IllegalArgumentException e) {
      throw invalid();
    }
  }

  private ApiException invalid() {
    return new ApiException(401, "UNAUTHENTICATED", "Access token is invalid or expired.");
  }
}
