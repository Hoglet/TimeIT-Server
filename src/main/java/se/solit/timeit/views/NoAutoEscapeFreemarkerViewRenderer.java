package se.solit.timeit.views;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.google.common.collect.ImmutableMap;

import freemarker.core.UndefinedOutputFormat;
import freemarker.template.Configuration;
import freemarker.template.DefaultObjectWrapperBuilder;
import freemarker.template.Template;
import freemarker.template.Version;

import io.dropwizard.views.common.View;
import io.dropwizard.views.common.ViewRenderException;
import io.dropwizard.views.common.ViewRenderer;

/**
 * FreeMarker {@link ViewRenderer} that keeps the pre-Dropwizard-1.x behavior:
 * no HTML auto-escaping. Values that need escaping use {@code ?html} explicitly,
 * and views emit raw HTML strings. (Dropwizard 1.3.x enables HTML auto-escaping
 * and rejects {@code ?html}.)
 */
public class NoAutoEscapeFreemarkerViewRenderer implements ViewRenderer
{
	private static final Pattern		FILE_PATTERN		= Pattern.compile("\\.ftl[hx]?");
	private static final Version		FREEMARKER_VERSION	= Configuration.VERSION_2_3_32;

	private final TemplateLoader		loader;
	private final LoadingCache<Class<?>, Configuration>	configurationCache;

	public NoAutoEscapeFreemarkerViewRenderer()
	{
		this.loader = new TemplateLoader();
		this.configurationCache = CacheBuilder.newBuilder().concurrencyLevel(128).build(loader);
	}

	private static class TemplateLoader extends CacheLoader<Class<?>, Configuration>
	{
		private Map<String, String>	baseConfig	= ImmutableMap.of();

		@Override
		public Configuration load(Class<?> key) throws Exception
		{
			Configuration configuration = new Configuration(FREEMARKER_VERSION);
			configuration.setObjectWrapper(new DefaultObjectWrapperBuilder(FREEMARKER_VERSION).build());
			configuration.loadBuiltInEncodingMap();
			configuration.setDefaultEncoding(StandardCharsets.UTF_8.name());
			configuration.setClassForTemplateLoading(key, "/");
			// No auto-escaping; values escape explicitly with ?html. Matches pre-1.x behavior.
			configuration.setOutputFormat(UndefinedOutputFormat.INSTANCE);
			for (Map.Entry<String, String> entry : baseConfig.entrySet())
			{
				configuration.setSetting(entry.getKey(), entry.getValue());
			}
			return configuration;
		}

		void setBaseConfig(Map<String, String> baseConfig)
		{
			this.baseConfig = baseConfig;
		}
	}

	@Override
	public boolean isRenderable(View view)
	{
		return FILE_PATTERN.matcher(view.getTemplateName()).find();
	}

	@Override
	public void render(View view, Locale locale, OutputStream output) throws IOException
	{
		try
		{
			Configuration configuration = configurationCache.getUnchecked(view.getClass());
			Charset charset = view.getCharset().orElseGet(() -> Charset.forName(configuration.getEncoding(locale)));
			Template template = configuration.getTemplate(view.getTemplateName(), locale, charset.name());
			template.process(view, new OutputStreamWriter(output, template.getEncoding()));
		}
		catch (Exception e)
		{
			throw new ViewRenderException(e);
		}
	}

	@Override
	public void configure(Map<String, String> baseConfig)
	{
		this.loader.setBaseConfig(baseConfig);
	}

	@Override
	public String getConfigurationKey()
	{
		return "freemarker";
	}
}
