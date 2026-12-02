package se.solit.timeit.views;

import java.sql.SQLException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.HttpSession;

import se.solit.timeit.entities.Time;
import se.solit.timeit.entities.User;

import jakarta.ws.rs.core.UriInfo;

public class EditTimeView extends BaseView
{
	private final Time               time;

	private final DateTimeFormatter  dateFormatter = DateTimeFormatter.ofPattern("yyy-MM-dd");
	private final DateTimeFormatter  timeFormatter = DateTimeFormatter.ofPattern("HH:mm");
	private final ZoneId             zone          = ZonedDateTime.now().getZone();
	
	public EditTimeView(EntityManagerFactory emf, Time time, User user, UriInfo context, HttpSession session)
	{
		super("editTime.ftl", user, context, session);
		this.time = time;
	}

	public Time getTime()
	{
		return time;
	}

	public String getStartDate()
	{
		return time.getStart().atZone(zone).format(dateFormatter);
	}

	public String getStartTime()
	{
		return time.getStart().atZone(zone).format(timeFormatter);
	}

	public String getStopTime()
	{
		return time.getStop().atZone(zone).format(timeFormatter);
	}

	public String getTaskName() throws SQLException
	{
		return time.getTask().getName();
	}

}
