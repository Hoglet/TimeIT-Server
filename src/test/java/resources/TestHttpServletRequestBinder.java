package resources;

import jakarta.servlet.http.HttpServletRequest;

import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.mockito.Mockito;

/**
 * Binds a (mock) {@link HttpServletRequest} so Dropwizard's {@code @Session} support
 * can construct its {@code HttpSessionFactory} in non-servlet Jersey test containers.
 */
public class TestHttpServletRequestBinder extends AbstractBinder
{
	@Override
	protected void configure()
	{
		bind(Mockito.mock(HttpServletRequest.class)).to(HttpServletRequest.class);
	}
}
