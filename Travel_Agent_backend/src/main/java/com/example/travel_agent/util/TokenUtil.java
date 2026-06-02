//package com.example.tomatomall.util;
//
//import com.auth0.jwt.JWT;
//import com.auth0.jwt.JWTVerifier;
//import com.auth0.jwt.algorithms.Algorithm;
//import com.auth0.jwt.exceptions.JWTVerificationException;
//import com.auth0.jwt.interfaces.DecodedJWT;
//import com.example.tomatomall.po.User;
//import com.example.tomatomall.repository.UserRepository;
//import io.jsonwebtoken.Claims;
//import io.jsonwebtoken.Jwts;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Component;
//
//import java.util.Date;
//
//@Component
//public class TokenUtil {
//
//    private static final long EXPIRE_TIME = 24 * 60 * 60 * 1000; // 24 hours
//
//    @Autowired
//    private UserRepository userRepository;
//
//    public String generateToken(User user) {
//        Date now = new Date();
//        Date expiryDate = new Date(now.getTime() + EXPIRE_TIME);
//
//        return JWT.create()
//                .withSubject(user.getUsername())
//                .withIssuedAt(now)
//                .withExpiresAt(expiryDate)
//                .withAudience(String.valueOf(user.getId()))
//                .sign(Algorithm.HMAC256(user.getPassword()));
//    }
//
//    public boolean verifyToken(String token) {
//        try {
//            DecodedJWT decodedJWT = JWT.decode(token);
//            String username = decodedJWT.getSubject();
//            Integer userId = Integer.parseInt(decodedJWT.getAudience().get(0));
//            User user = userRepository.findById(userId).orElse(null);
//
//            if (user == null || !user.getUsername().equals(username)) {
//                return false;
//            }
//
//            Algorithm algorithm = Algorithm.HMAC256(user.getPassword());
//            JWTVerifier verifier = JWT.require(algorithm).build();
//            verifier.verify(token);
//            return true;
//        } catch (JWTVerificationException | IllegalArgumentException e) {
//            return false;
//        }
//    }
//
//    public User getUser(String token) {
//        try {
//            DecodedJWT decodedJWT = JWT.decode(token);
//            Integer userId = Integer.parseInt(decodedJWT.getAudience().get(0));
//            return userRepository.findById(userId).orElse(null);
//        } catch (Exception e) {
//            return null;
//        }
//    }
//
//
//}

package com.example.travel_agent.util;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.example.travel_agent.po.User;
import com.example.travel_agent.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;
@Component
public class TokenUtil {

    private static final long EXPIRE_TIME = 24 * 60 * 60 * 1000; // 24 hours

    @Value("${jwt.secret:my-secret-key}")
    private String secretKey;

    @Autowired
    private UserRepository userRepository;

    public String generateToken(User user) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + EXPIRE_TIME);

        return JWT.create()
                .withSubject(user.getUsername())
                .withIssuedAt(now)
                .withExpiresAt(expiryDate)
                .withAudience(String.valueOf(user.getId()))
                .sign(Algorithm.HMAC256(secretKey));
    }

    public boolean verifyToken(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(secretKey);
            JWTVerifier verifier = JWT.require(algorithm).build();
            DecodedJWT decodedJWT = verifier.verify(token);
            String username = decodedJWT.getSubject();
            Integer userId = Integer.parseInt(decodedJWT.getAudience().get(0));
            User user = userRepository.findById(userId).orElse(null);

            if (user == null || !user.getUsername().equals(username)) {
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public User getUser(String token) {
        try {
            Algorithm algorithm = Algorithm.HMAC256(secretKey);
            JWTVerifier verifier = JWT.require(algorithm).build();
            DecodedJWT decodedJWT = verifier.verify(token);
            Integer userId = Integer.parseInt(decodedJWT.getAudience().get(0));
            return userRepository.findById(userId).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }
}
