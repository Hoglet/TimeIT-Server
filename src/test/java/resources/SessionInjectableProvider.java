package resources;

import io.dropwizard.jersey.sessions.Session;

import java.lang.reflect.Type;
import java.util.function.Function;

import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.server.ContainerRequest;
import org.glassfish.jersey.server.model.Parameter;
import org.glassfish.jersey.server.spi.internal.ValueParamProvider;

/**
 * Jersey test provider injecting a fixed instance for {@code @Session} annotated parameters.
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
		bind(new SessionValueFactoryProvider(type, instance)).to(ValueParamProvider.class);
	}

	public static class SessionValueFactoryProvider implements ValueParamProvider
	{
		private final Class<?>	type;
		private final Object	instance;

		public SessionValueFactoryProvider(Class<?> type, Object instance)
		{
			this.type = type;
			this.instance = instance;
		}

		@Override
		public Function<ContainerRequest, ?> getValueProvider(Parameter parameter)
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
			return (ContainerRequest request) -> value;
		}

		@Override
		public PriorityType getPriority()
		{
			return ValueParamProvider.Priority.NORMAL;
		}
	}
}
