package se.solit.timeit.application;

import java.io.IOException;
import java.io.Writer;

/**
 * EclipseLink platform for H2 2.x.
 *
 * <p>EclipseLink renders boolean literals as {@code 1}/{@code 0} when inlining SQL.
 * H2 2.x no longer compares a {@code BOOLEAN} column with an integer
 * ({@code FLAG = 0} is rejected), so boolean literals are rendered as the
 * standard SQL {@code TRUE}/{@code FALSE} keywords instead.
 */
public class H2DatabasePlatform extends org.eclipse.persistence.platform.database.H2Platform
{
	private static final long serialVersionUID = 1L;

	@Override
	protected void appendBoolean(Boolean bool, Writer writer) throws IOException
	{
		if (bool)
		{
			writer.write("TRUE");
		}
		else
		{
			writer.write("FALSE");
		}
	}
}
