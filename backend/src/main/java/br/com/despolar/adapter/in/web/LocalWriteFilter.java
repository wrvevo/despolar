package br.com.despolar.adapter.in.web;
import br.com.despolar.adapter.out.persistence.Store;
import br.com.despolar.application.legacy.*;
import br.com.despolar.domain.PolarizationRules;


import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/** Bloqueia formulários cross-origin simples: gravações exigem cabeçalho customizado.
 * Apenas protótipo local, NÃO substitui autenticação para exposição na rede/internet. */
@Component
public class LocalWriteFilter extends OncePerRequestFilter {
  @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
    throws IOException,ServletException {
    String method=request.getMethod();
    if((method.equals("POST")||method.equals("PATCH")||method.equals("PUT")||method.equals("DELETE")) &&
       !"1".equals(request.getHeader("X-Despolar-Local"))) {
      response.sendError(403,"Ação local não autorizada");return;
    }
    chain.doFilter(request,response);
  }
}
