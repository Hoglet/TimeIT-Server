package resources;

import io.dropwizard.auth.Auth;
import io.dropwizard.auth.AuthenticationException;
import io.dropwizard.auth.Authenticator;
import io.dropwizard.auth.basic.BasicCredentials;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

import javax.inject.Inject;
import javax.inject.Singleton;
import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.Response;

import org.glassfish.hk2.api.Factory;
import org.glassfish.hk2.api.InjectionResolver;
import org.glassfish.hk2.api.ServiceLocator;
import org.glassfish.hk2.api.TypeLiteral;
import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.server.ContainerRequest;
import org.glassfish.jersey.server.internal.inject.AbstractValueFactoryProvider;
import org.glassfish.jersey.server.internal.inject.MultivaluedParameterExtractorProvider;
import org.glassfish.jersey.server.internal.inject.ParamInjectionResolver;
import org.glassfish.jersey.server.model.Parameter;
import org.glassfish.jersey.server.spi.internal.ValueFactoryProvider;

import se.solit.timeit.entities.User;

/**
 * Jersey 2 test provider implementing {@code @Auth} with HTTP basic auth,
 * reading credentials from the {@link ContainerRequest}.
 *
 * <p>Dropwizard 1.x semantics: {@code @Auth User} is required,
 * {@code @Auth Optional<User>} is optional.
 */
public class TestAuthInjectableProvider extends AbstractValueFactoryProvider
{
	private final Authenticator<BasicCredentials, User>	authenticator;

	@Inject
	public TestAuthInjectableProvider(MultivaluedParameterExtractorProvider mpep, ServiceLocator locator,
			Authenticator<BasicCredentials, User> authenticator)
	{
		super(mpep, locator, Parameter.Source.UNKNOWN);
		this.authenticator = authenticator;
	}

	@Override
	protected Factory<?> createValueFactory(Parameter parameter)
	{
		Auth auth = parameter.getAnnotation(Auth.class);
		if (auth == null)
		{
			return null;
		}
		final boolean optional = parameter.getRawType() == Optional.class;
		Class<?> targetType = parameter.getRawType();
		if (optional)
		{
			targetType = extractOptionalType(parameter.getType());
		}
		if (!User.class.isAssignableFrom(targetType))
		{
			return null;
		}
		final boolean required = !optional;
		return new Factory<Object>()
		{
			@Override
			public Object provide()
			{
				User principal = null;
				String header = null;
				ContainerRequest request = getLocator().getService(ContainerRequest.class);
				if (request != null)
				{
					header = request.getHeaderString("Authorization");
				}
				if (header != null && header.startsWith("Basic "))
				{
					try
					{
						String decoded = new String(Base64.getDecoder().decode(header.substring("Basic ".length())),
								StandardCharsets.UTF_8);
						int idx = decoded.indexOf(':');
						if (idx > 0)
						{
							BasicCredentials credentials = new BasicCredentials(decoded.substring(0, idx),
									decoded.substring(idx + 1));
							principal = authenticator.authenticate(credentials).orElse(null);
						}
					}
					catch (AuthenticationException | IllegalArgumentException e)
					{
						principal = null;
					}
				}
				if (optional)
				{
					return Optional.ofNullable(principal);
				}
				if (principal == null && required)
				{
					throw new WebApplicationException(Response.Status.UNAUTHORIZED);
				}
				return principal;
			}

			@Override
			public void dispose(Object instance)
			{
				/* nothing */
			}
		};
	}

	private static Class<?> extractOptionalType(Type type)
	{
		if (type instanceof ParameterizedType)
		{
			Type[] args = ((ParameterizedType) type).getActualTypeArguments();
			if (args.length == 1 && args[0] instanceof Class)
			{
				return (Class<?>) args[0];
			}
		}
		return Object.class;
	}

	public static class Binder extends AbstractBinder
	{
		private final Authenticator<BasicCredentials, User>	authenticator;

		public Binder(Authenticator<BasicCredentials, User> authenticator)
		{
			this.authenticator = authenticator;
		}

		@Override
		protected void configure()
		{
			bind(authenticator).to(new TypeLiteral<Authenticator<BasicCredentials, User>>()
			{
			});
			bind(TestAuthInjectableProvider.class).to(ValueFactoryProvider.class).in(Singleton.class);
			bind(AuthInjectionResolver.class).to(new TypeLiteral<InjectionResolver<Auth>>()
			{
			}).in(Singleton.class);
		}
	}

	public static class AuthInjectionResolver extends ParamInjectionResolver<Auth>
	{
		public AuthInjectionResolver()
		{
			super(TestAuthInjectableProvider.class);
		}
	}
}
