package se.solit.timeit.resources;

import io.dropwizard.auth.Auth;
import io.dropwizard.jersey.caching.CacheControl;
import io.dropwizard.jersey.sessions.Session;
import io.dropwizard.views.common.View;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.TimeUnit;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;

import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.User;
import se.solit.timeit.views.DayReportView;
import se.solit.timeit.views.MonthReportView;
import se.solit.timeit.views.TaskDetailReportView;
import se.solit.timeit.views.YearReportView;

import jakarta.ws.rs.core.UriInfo;

@Path("/report")
public class ReportResource
{
	private final EntityManagerFactory	emf;
	private final UserDAO				userDAO;

	public ReportResource(EntityManagerFactory emf)
	{
		this.emf = emf;
		userDAO = new UserDAO(emf);
	}

	@GET
	@Produces("text/html;charset=UTF-8")
	@Path("/{username}/{year}")
	@CacheControl(maxAge = 15, maxAgeUnit = TimeUnit.MINUTES)
	public View getYearReport(@Auth User user, @PathParam("username") final String username,
			@PathParam("year") final int year, @Context UriInfo context, @Session HttpSession session)
	{
		ZoneId zone = ZonedDateTime.now().getZone();
		YearReportView result = null;
		if (user.getUsername().equals(username))
		{
			User userToShow = userDAO.getUser(username);

			ZonedDateTime pointInTime = ZonedDateTime.of(year, 1, 1, 1, 1, 0, 0, zone);
			result = new YearReportView(emf, pointInTime, user, userToShow, context, session);
		}
		else
		{
			throw new WebApplicationException(Response.Status.UNAUTHORIZED);
		}
		return result;
	}

	@GET
	@Produces("text/html;charset=UTF-8")
	@Path("/{username}/{year}/{month}")
	@CacheControl(maxAge = 15, maxAgeUnit = TimeUnit.MINUTES)
	public View getMonthReport(@Auth User user, @PathParam("username") final String username,
			@PathParam("year") final int year, @PathParam("month") final int month, @Context UriInfo context,
			@Session HttpSession session)
	{
		ZoneId zone = ZonedDateTime.now().getZone();
		MonthReportView result = null;
		if (user.getUsername().equals(username))
		{
			User userToShow = userDAO.getUser(username);

			ZonedDateTime pointInTime = ZonedDateTime.of(year, month, 1, 1, 1, 0, 0, zone);
			result = new MonthReportView(emf, pointInTime, user, userToShow, context, session);
		}
		else
		{
			throw new WebApplicationException(Response.Status.UNAUTHORIZED);
		}
		return result;
	}

	@GET
	@Produces("text/html;charset=UTF-8")
	@Path("/{username}/{year}/{month}/{day}")
	public View getDayReport(@Auth User user, @PathParam("username") final String username,
			@PathParam("year") final int year, @PathParam("month") final int month, @PathParam("day") final int day,
			@Context UriInfo context, @Session HttpSession session)
	{
		ZoneId zone = ZonedDateTime.now().getZone();
		DayReportView result = null;
		if (user.getUsername().equals(username))
		{
			User userToShow = userDAO.getUser(username);

			ZonedDateTime pointInTime = ZonedDateTime.of(year, month, day, 1, 1, 0, 0, zone);
			result = new DayReportView(emf, pointInTime, user, userToShow, context, session);
		}
		else
		{
			throw new WebApplicationException(Response.Status.UNAUTHORIZED);
		}
		return result;
	}

	@GET
	@Produces("text/html;charset=UTF-8")
	@Path("/{username}/{year}/{month}/{day}/{task}")
	public View getTaskDetailReport(@Auth User user, @PathParam("username") final String username,
			@PathParam("year") final int year, @PathParam("month") final int month, @PathParam("day") final int day,
			@PathParam("task") final String taskid,
			@Context UriInfo context, @Session HttpSession session)
	{
		if (session != null)
		{
			session.setAttribute("returnPoint", context.getPath());
		}
		TaskDetailReportView result = null;
		if (user.getUsername().equals(username))
		{
			User userToShow = userDAO.getUser(username);
			ZoneId zone = ZonedDateTime.now().getZone();
			ZonedDateTime pointInTime = ZonedDateTime.of(year, month, day, 1, 1, 0, 0, zone);
			result = new TaskDetailReportView(emf, pointInTime, user, userToShow, taskid, context, session);
		}
		else
		{
			throw new WebApplicationException(Response.Status.UNAUTHORIZED);
		}
		return result;
	}

}
