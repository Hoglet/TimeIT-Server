package se.solit.timeit.resources;

import io.dropwizard.auth.Auth;
import io.dropwizard.jersey.sessions.Session;
import io.dropwizard.views.common.View;

import java.net.URISyntaxException;
import java.util.Optional;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;

import se.solit.timeit.entities.User;
import se.solit.timeit.views.IndexView;
import se.solit.timeit.views.LandingView;

import jakarta.ws.rs.core.UriInfo;

@Path("/")
public class IndexResource extends BaseResource
{
	private final EntityManagerFactory	emf;

	public IndexResource(EntityManagerFactory emf)
	{
		this.emf = emf;
	}

	@GET
	@Produces("text/html;charset=UTF-8")
	public View landingPage(@Auth Optional<User> user, @Context UriInfo context,
			@Session HttpSession session)
	{
		if (!user.isPresent())
		{
			return new LandingView(context, session);
		}
		else
		{
			return new IndexView(user.get(), emf, context, session);
		}
	}

	@GET
	@Path("/login")
	@Produces("text/html;charset=UTF-8")
	public View loginPage(@Auth User user) throws URISyntaxException
	{
		throw redirect("/");
	}
}
