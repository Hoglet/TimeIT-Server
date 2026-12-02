package resources;

import io.dropwizard.testing.junit5.ResourceExtension;
import io.dropwizard.views.common.ViewMessageBodyWriter;

import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;

import javax.mail.MessagingException;
import javax.mail.internet.AddressException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.Query;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.HttpHeaders;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import se.solit.timeit.dao.LoginKeyDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.LoginKey;
import se.solit.timeit.entities.User;
import se.solit.timeit.resources.CredentialRecoveryResource;
import se.solit.timeit.utilities.Crypto;
import se.solit.timeit.utilities.Email;

import com.codahale.metrics.MetricRegistry;
import com.google.common.collect.ImmutableList;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.Form;

@ExtendWith(DropwizardExtensionsSupport.class)
public class TestCredentialRecoveryResource
{

	private static EntityManagerFactory		emf			= Persistence.createEntityManagerFactory("test");

	private final static HttpSession		mockSession	= Mockito.mock(HttpSession.class);
	private static MockMailer				mockMailer	= new MockMailer();


	public static final ResourceExtension	resources	= ResourceExtension
																.builder()
																.addResource(
																		new CredentialRecoveryResource(emf, mockMailer))
																.addProvider(
																		new io.dropwizard.jersey.sessions.SessionFactoryProvider.Binder())
																	.addProvider(new org.glassfish.hk2.utilities.binding.AbstractBinder() {
																		protected void configure() {
																			jakarta.servlet.http.HttpServletRequest mockReq = org.mockito.Mockito.mock(jakarta.servlet.http.HttpServletRequest.class);
																			org.mockito.Mockito.when(mockReq.getSession(org.mockito.ArgumentMatchers.anyBoolean())).thenReturn(mockSession);
																			org.mockito.Mockito.when(mockReq.getSession()).thenReturn(mockSession);
																			bind(mockReq).to(jakarta.servlet.http.HttpServletRequest.class);
																		}
																	})
																.addProvider(
																		new ViewMessageBodyWriter(
																				new MetricRegistry(), ImmutableList.of(new se.solit.timeit.views.NoAutoEscapeFreemarkerViewRenderer())))
																.setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	static String							mailaddress	= "mepa@mail.org";

	private final static User				user		= new User("username", "tester", "password", mailaddress,
																null);
	private static LoginKeyDAO				loginKeyDAO;

	private static UserDAO					userDAO;


	// Collection to store attributes keys/values
	final ConcurrentHashMap<String, Object> attributes = new ConcurrentHashMap<String, Object>();     


	@BeforeAll
	public static void beforeClass() throws SQLException, AddressException
	{
		loginKeyDAO = new LoginKeyDAO(emf);
		userDAO = new UserDAO(emf);
		userDAO.add(user);
	}

	@AfterEach
	public void After()
	{
		EntityManager em = emf.createEntityManager();
		try
		{
			em.getTransaction().begin();
			Query query = em.createQuery("DELETE FROM LoginKey l");
			query.executeUpdate();
			em.getTransaction().commit();
		}
		finally
		{
			em.close();
		}

	}

	@AfterAll
	public static void afterClass()
	{
		emf.close();
	}

	@Test
	public final void testRecover()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/recover/").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<H1>Recovering password</H1>"));
		Assertions.assertTrue(actual.contains("<form method=\"POST\" action='/recover'"));
	}

	@Test
	public final void testRecoverPost() throws MessagingException
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/recover/").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);

		try
		{
			Form form = new Form();
			form.param("address", mailaddress);
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		Email capturedEmail = mockMailer.getEmail();
		EntityManager em = emf.createEntityManager();
		Query query = em.createQuery("SELECT l FROM LoginKey l");
		LoginKey result = (LoginKey) query.getSingleResult();
		Assertions.assertTrue(capturedEmail.message.contains("/recover/" + result.getId().toString()));
	}

	@Test
	public final void testRecoverPost_fail1() throws MessagingException
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/recover/").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);

		// Mock setAttribute
		Mockito.doAnswer(new Answer<Void>() 
		{
		    @Override
		    public Void answer(InvocationOnMock invocation) throws Throwable 
		    {
		        String key = (String) invocation.getArguments()[0];
		        Object value = invocation.getArguments()[1];
		        attributes.put(key, value);
		        System.out.println("put attribute key="+key+", value="+value);
		        return null;
		    }
		}).when(mockSession).setAttribute(Mockito.anyString(), Mockito.any());

		// Mock getAttribute
		Mockito.doAnswer(new Answer<Object>() {
		    @Override
		    public Object answer(InvocationOnMock invocation) throws Throwable {
		        String key = (String) invocation.getArguments()[0];
		        Object value = attributes.get(key);
		        System.out.println("get attribute value for key="+key+" : "+value);
		        return value;
		    }
		}).when(mockSession).getAttribute(Mockito.anyString());

		
		
		
		try
		{
			Form form = new Form();
			form.param("address", "wrong@address.org");
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
		Assertions.assertEquals("No user connected to wrong@address.org", mockSession.getAttribute("message"));
	}

	@Test
	public final void testChangePassword()
	{
		Client client = resources.client();
		LoginKey loginKey = new LoginKey(user);
		loginKeyDAO.add(loginKey);
		WebTarget resource = resources.getJerseyTest().target("/recover/" + loginKey.getId()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<h2>New password</h2>"));
		Assertions.assertTrue(actual.contains("form method=\"POST\" action='/recover/" + loginKey.getId()));
	}

	@Test
	public final void testChangePassword_noKey()
	{
		Client client = resources.client();
		LoginKey loginKey = new LoginKey(user);
		WebTarget resource = resources.getJerseyTest().target("/recover/" + loginKey.getId()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		try
		{
			resource.request("text/html").get(String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (WebApplicationException e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testChangePasswordPost() throws MessagingException
	{
		Client client = resources.client();
		LoginKey loginKey = new LoginKey(user);
		loginKeyDAO.add(loginKey);
		WebTarget resource = resources.getJerseyTest().target("/recover/" + loginKey.getId()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		String password = "banana";

		try
		{
			Form form = new Form();
			form.param("password", password);
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
		User daUser = userDAO.getUser(user.getUsername());
		Assertions.assertEquals(Crypto.encrypt(password), daUser.getPassword());

	}

}
