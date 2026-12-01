package resources;

import io.dropwizard.jersey.sessions.Session;

import java.lang.reflect.Type;

import org.glassfish.hk2.api.Factory;
import org.glassfish.hk2.api.InjectionResolver;
import org.glassfish.hk2.api.ServiceHandle;
import org.glassfish.hk2.api.ServiceLocator;
import org.glassfish.hk2.api.TypeLiteral;
import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.server.model.Parameter;
import org.glassfish.jersey.server.spi.internal.ValueFactoryProvider;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Jersey 2 test provider injecting a fixed instance for {@code @Session} annotated parameters.
 */
public class SessionInjectableProvider<T> extends AbstractBinder
{
	private final Class<T>	type;
	private final T			instance;

	@SuppressWarnings("unchecked")
	public SessionInjectableProvider(Type type, T instance)
	{
		this.type = (Class<T>) type;
		this.instance = instance;
	}

	@Override
	protected void configure()
	{
		bind(new SessionValueFactoryProvider(type, instance)).to(ValueFactoryProvider.class);
		bind(SessionInjectionResolver.class).to(new TypeLiteral<InjectionResolver<Session>>()
		{
		}).in(Singleton.class);
	}

	public static class SessionValueFactoryProvider implements ValueFactoryProvider
	{
		private final Class<?>	type;
		private final Object	instance;

		public SessionValueFactoryProvider(Class<?> type, Object instance)
		{
			this.type = type;
			this.instance = instance;
		}

		@Override
		public Factory<?> getValueFactory(Parameter parameter)
		{
			if (parameter.getAnnotation(Session.class) == null)
			{
				return null;
			}
			if (!type.isAssignableFrom(parameter.getRawType()))
			{
				return null;
			}
			final Object value = instance;
			return new Factory<Object>()
			{
				@Override
				public Object provide()
				{
					return value;
				}

				@Override
				public void dispose(Object instance)
				{
					/* nothing */
				}
			};
		}

		@Override
		public PriorityType getPriority()
		{
			return ValueFactoryProvider.Priority.NORMAL;
		}

		public Object provideInstance(java.lang.reflect.Type requiredType)
		{
			if (type.isAssignableFrom(requiredType instanceof Class ? (Class<?>) requiredType : type))
			{
				return instance;
			}
			return instance;
		}
	}

	@Singleton
	public static class SessionInjectionResolver implements InjectionResolver<Session>
	{
		private final ServiceLocator locator;

		@Inject
		public SessionInjectionResolver(ServiceLocator locator)
		{
			this.locator = locator;
		}

		@Override
		public Object resolve(org.glassfish.hk2.api.Injectee injectee, ServiceHandle<?> root)
		{
			Parameter parameter = null;
			if (injectee.getRequiredType() != null)
			{
				// route through our value factory provider via Jersey infrastructure is complex;
				// fall back: find our provider and ask it.
			}
			for (ValueFactoryProvider vfp : locator.getAllServices(ValueFactoryProvider.class))
			{
				if (vfp instanceof SessionValueFactoryProvider)
				{
					// Parameter construction is non-trivial; instead return instance directly
					return ((SessionValueFactoryProvider) vfp).provideInstance(injectee.getRequiredType());
				}
			}
			return null;
		}

		@Override
		public boolean isConstructorParameterIndicator()
		{
			return true;
		}

		@Override
		public boolean isMethodParameterIndicator()
		{
			return true;
		}
	}
}
