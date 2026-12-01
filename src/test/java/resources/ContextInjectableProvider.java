package resources;

import java.lang.reflect.Type;

import org.glassfish.hk2.utilities.binding.AbstractBinder;

/**
 * Jersey 2 test provider. Kept for API compatibility; Jersey natively injects {@code @Context} types.
 */
public class ContextInjectableProvider<T> extends AbstractBinder
{
	@SuppressWarnings("unused")
	private final Type	type;
	@SuppressWarnings("unused")
	private final T		instance;

	public ContextInjectableProvider(Type type, T instance)
	{
		this.type = type;
		this.instance = instance;
	}

	@Override
	protected void configure()
	{
		/* Nothing to bind; Jersey provides @Context injection natively. */
	}
}
