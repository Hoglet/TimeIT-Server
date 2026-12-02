package io.dropwizard.testing;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Drop-in replacement for {@code io.dropwizard.testing.FixtureHelpers}, which
 * was removed in Dropwizard 3. Reads a classpath resource as a UTF-8 string.
 */
public final class FixtureHelpers
{

	private FixtureHelpers()
	{
	}

	public static String fixture(String filename)
	{
		try (InputStream in = FixtureHelpers.class.getClassLoader().getResourceAsStream(filename))
		{
			if (in == null)
			{
				throw new UncheckedIOException(new IOException("Fixture not found on classpath: " + filename));
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

}
