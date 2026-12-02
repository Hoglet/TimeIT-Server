package se.solit.timeit.application;

import java.io.IOException;
import java.time.ZonedDateTime;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;


public class CacheControlFilter implements Filter
{

	private static final int	CACHE_MAX_AGE	= 500000;

	@Override
	public void doFilter(ServletRequest request, ServletResponse response,
			FilterChain chain) throws IOException, ServletException
	{

		HttpServletResponse resp = (HttpServletResponse) response;

		// Add whatever headers you want here
		resp.setHeader("Cache-Control", "public, max-age=" + CACHE_MAX_AGE);
		resp.setHeader("Expires", ZonedDateTime.now().plusSeconds(CACHE_MAX_AGE) + "");

		chain.doFilter(request, response);
	}

	@Override
	public void destroy()
	{
		/* Only needs to exist */
	}

	@Override
	public void init(FilterConfig arg0) throws ServletException
	{
		/* Only needs to exist */
	}

}
