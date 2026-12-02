package views;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.servlet.http.HttpSession;

import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;

import se.solit.timeit.entities.User;
import se.solit.timeit.views.BaseView;

import jakarta.ws.rs.core.UriInfo;

public class TestBaseView
{
	private static EntityManagerFactory	emf	= Persistence.createEntityManagerFactory("test");

	@AfterClass
	public static void afterClass()
	{
		emf.close();
	}

	@Test
	public final void testGetCurrentUser()
	{
		HttpSession session = Mockito.mock(HttpSession.class);
		User user = new User("minion", "Do Er", "password", "email", null);
		BaseView view = new BaseView("index.ftl", user, null, session);
		Assert.assertEquals(view.getCurrentUser(), user);
	}

	@Test
	public final void testGetClassess()
	{
		User user = new User("minion", "Do Er", "password", "email", null);
		UriInfo context = Mockito.mock(UriInfo.class);
		
		Mockito.when(context.getPath()).thenReturn("report/");
		

		HttpSession session = Mockito.mock(HttpSession.class);
		BaseView view = new BaseView("index.ftl", user, context, session);
		Assert.assertEquals("selected", view.getClasses("report"));

		Mockito.when(context.getPath()).thenReturn("/");
		view = new BaseView("index.ftl", user, context, session);
		Assert.assertEquals("", view.getClasses("report"));

	}
}
