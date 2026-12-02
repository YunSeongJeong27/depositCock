package com.depositcock.app;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

import com.depositcock.common.ErrorCode;
import com.depositcock.common.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 판매자 브라우저에 열린 다른 웹사이트가 입금콕 API 를 몰래 부르지 못하게 막는다 (13-5-9).
 * 입금콕 서버는 판매자 PC 의 127.0.0.1 에만 열려 있지만, 판매자가 연 다른 사이트의 스크립트도 127.0.0.1 로 요청을 보낼 수 있다.
 * - 전용 헤더(X-Requested-With: depositcock): 다른 사이트는 이 헤더를 붙여 보내려면 브라우저의 사전 확인(CORS)을 거쳐야 하는데
 *   입금콕은 허락하지 않으므로 보낼 수 없다 (밴드 토큰으로 댓글을 다는 요청 등을 막음)
 * - Host 가 localhost·127.0.0.1 인지: 다른 도메인 이름을 127.0.0.1 로 돌려 응답을 읽는 방법(DNS 리바인딩)을 막는다
 * /api/app/ping 은 설치 앱이 "이미 켜져 있는지" 볼 때 쓰므로 헤더 없이 받는다 (돌려주는 값은 앱 이름·버전뿐).
 */
@Component
public class LocalOnlyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Requested-With";
    public static final String HEADER_VALUE = "depositcock";
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]", "::1");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/") || path.equals("/api/app/ping");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // getServerName() 은 요청의 Host 헤더에서 온다 (다른 도메인 이름으로 들어오면 그 이름)
        if (!isLocalHost(request.getServerName()) || !HEADER_VALUE.equals(request.getHeader(HEADER))) {
            ProblemWriter.write(response, ErrorCode.LOCAL_ONLY);
            return;
        }
        chain.doFilter(request, response);
    }

    static boolean isLocalHost(String hostHeader) {
        if (hostHeader == null || hostHeader.isBlank()) {
            return false;
        }
        String host = hostHeader.trim().toLowerCase(Locale.ROOT);
        if (host.startsWith("[")) {
            int end = host.indexOf(']');
            host = end < 0 ? host : host.substring(0, end + 1);
        } else if (host.indexOf(':') == host.lastIndexOf(':') && host.contains(":")) {
            host = host.substring(0, host.indexOf(':'));
        }
        return LOCAL_HOSTS.contains(host);
    }
}
