package in.celest.xash3d;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.PixelFormat;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.concurrent.locks.ReentrantLock;

/**
 * Активность движка. Всё, что здесь объявлено как native — это функции
 * в engine/platform/android/android_nosdl.c (макрос DECLARE_JNI_INTERFACE),
 * а public static методы — это то, что движок вызывает ИЗ C через
 * GetStaticMethodID в nativeInit(). Имена и сигнатуры менять нельзя —
 * они зашиты в уже собранный libxash.so строкой при поиске метода.
 */
public class XashActivity extends Activity implements SurfaceHolder.Callback
{
	private static final String TAG = "Xash3D";

	private static XashActivity sInstance;

	private EngineSurface mSurface;
	private Thread mEngineThread;
	private final Object mSurfaceLock = new Object();

	// EGL state
	private EGLDisplay mEglDisplay = EGL14.EGL_NO_DISPLAY;
	private EGLContext mEglContext = EGL14.EGL_NO_CONTEXT;
	private EGLSurface mEglSurface = EGL14.EGL_NO_SURFACE;
	private EGLConfig  mEglConfig;
	private final ReentrantLock mEglLock = new ReentrantLock();

	// =====================================================================
	// native функции движка (реализованы в libxash.so, объявлять здесь
	// только сигнатуры — тела в C, макрос DECLARE_JNI_INTERFACE)
	// =====================================================================
	public static native int  nativeInit( String[] argv );
	public static native void onNativeResize( int width, int height );
	public static native void nativeQuit();
	public static native void nativeSetPause( int pause );
	public static native void nativeUnPause();
	public static native void nativeKey( int down, int code );
	public static native void nativeString( String string );
	public static native void nativeTouch( int finger, int action, float x, float y );
	public static native void nativeBall( int id, byte ball, short xrel, short yrel );
	public static native void nativeHat( int id, byte hat, byte key, boolean down );
	public static native void nativeAxis( int id, byte axis, short val );
	public static native void nativeJoyButton( int id, byte button, boolean down );
	public static native void nativeJoyAdd( int id );
	public static native void nativeJoyDel( int id );
	public static native void nativeOnResume();
	public static native void nativeOnFocusChange();
	public static native void nativeOnPause();
	public static native void nativeOnDestroy();
	public static native int  setenv( String key, String value, boolean overwrite );
	public static native void nativeMouseMove( float x, float y );
	public static native int  nativeTestWritePermission( String jPath );

	static
	{
		System.loadLibrary( "xash" );
	}

	// =====================================================================
	// Activity lifecycle
	// =====================================================================
	@Override
	protected void onCreate( Bundle savedInstanceState )
	{
		super.onCreate( savedInstanceState );
		sInstance = this;

		requestWindowFeature( android.view.Window.FEATURE_NO_TITLE );
		getWindow().setFlags( WindowManager.LayoutParams.FLAG_FULLSCREEN,
		                      WindowManager.LayoutParams.FLAG_FULLSCREEN );
		getWindow().setFormat( PixelFormat.RGBX_8888 );

		mSurface = new EngineSurface( this );
		setContentView( mSurface );
		mSurface.getHolder().addCallback( this );

		startService( new Intent( this, XashService.class ) );
	}

	@Override
	protected void onResume()
	{
		super.onResume();
		nativeOnResume();
	}

	@Override
	protected void onPause()
	{
		nativeOnPause();
		super.onPause();
	}

	@Override
	public void onWindowFocusChanged( boolean hasFocus )
	{
		super.onWindowFocusChanged( hasFocus );
		nativeOnFocusChange();
	}

	@Override
	protected void onDestroy()
	{
		nativeOnDestroy();
		stopService( new Intent( this, XashService.class ) );
		sInstance = null;
		super.onDestroy();
	}

	// =====================================================================
	// SurfaceHolder.Callback — здесь стартует поток движка
	// =====================================================================
	@Override
	public void surfaceCreated( SurfaceHolder holder )
	{
		synchronized( mSurfaceLock )
		{
			if( mEngineThread == null )
			{
				mEngineThread = new Thread( new Runnable()
				{
					@Override
					public void run()
					{
						runEngine();
					}
				}, "XashEngineThread" );
				mEngineThread.start();
			}
		}
	}

	@Override
	public void surfaceChanged( SurfaceHolder holder, int format, int width, int height )
	{
		onNativeResize( width, height );
	}

	@Override
	public void surfaceDestroyed( SurfaceHolder holder )
	{
		nativeSetPause( 1 );
	}

	// Выполняется в mEngineThread. Host_Main() внутри nativeInit()
	// блокирует поток на всё время жизни движка — это НЕ баг, так задумано.
	private void runEngine()
	{
		// Путь к игровым данным — та же папка, что и в оригинальном приложении:
		// /storage/emulated/0/xash (см. страницу первого запуска в strings.xml)
		String gamedir = getExternalFilesDirCompat();
		setenv( "XASH3D_GAMEDIR", gamedir, true );

		Intent intent = getIntent();
		String[] argv = new String[0];
		if( intent != null && intent.hasExtra( "argv" ))
		{
			String[] extra = intent.getStringArrayExtra( "argv" );
			if( extra != null ) argv = extra;
		}

		Log.i( TAG, "Starting engine, gamedir=" + gamedir );
		int status = nativeInit( argv );
		Log.i( TAG, "Engine exited with status " + status );

		finish();
	}

	private String getExternalFilesDirCompat()
	{
		// Основной путь как в оригинале: <internal storage>/xash
		java.io.File primary = new java.io.File(
			android.os.Environment.getExternalStorageDirectory(), "xash" );
		if( !primary.exists() ) primary.mkdirs();
		if( primary.exists() && primary.canWrite() )
			return primary.getAbsolutePath();

		// Фолбэк: scoped-storage папка приложения (Android/data/.../files/xash)
		java.io.File fallback = new java.io.File( getExternalFilesDir( null ), "xash" );
		if( !fallback.exists() ) fallback.mkdirs();
		return fallback.getAbsolutePath();
	}

	// =====================================================================
	// static callback'и, которые вызывает движок из C (GetStaticMethodID)
	// Имена/сигнатуры зафиксированы в уже собранном libxash.so — не менять.
	// =====================================================================

	public static void swapBuffers()
	{
		if( sInstance == null ) return;
		sInstance.doSwapBuffers();
	}

	public static void toggleEGL( int state )
	{
		if( sInstance == null ) return;
		sInstance.doToggleEGL( state != 0 );
	}

	public static void showKeyboard( final int state )
	{
		if( sInstance == null ) return;
		sInstance.runOnUiThread( new Runnable()
		{
			@Override
			public void run()
			{
				android.view.inputmethod.InputMethodManager imm =
					(android.view.inputmethod.InputMethodManager)
					sInstance.getSystemService( Context.INPUT_METHOD_SERVICE );
				if( imm == null ) return;
				if( state != 0 )
					imm.showSoftInput( sInstance.mSurface, 0 );
				else
					imm.hideSoftInputFromWindow( sInstance.mSurface.getWindowToken(), 0 );
			}
		} );
	}

	public static void vibrate( int ms )
	{
		if( sInstance == null || ms <= 0 ) return;
		Vibrator v = (Vibrator) sInstance.getSystemService( Context.VIBRATOR_SERVICE );
		if( v == null ) return;
		if( Build.VERSION.SDK_INT >= Build.VERSION_CODES.O )
			v.vibrate( android.os.VibrationEffect.createOneShot( ms,
				android.os.VibrationEffect.DEFAULT_AMPLITUDE ));
		else
			v.vibrate( ms );
	}

	public static void messageBox( final String title, final String text )
	{
		if( sInstance == null ) return;
		sInstance.runOnUiThread( new Runnable()
		{
			@Override
			public void run()
			{
				Toast.makeText( sInstance, title + ": " + text, Toast.LENGTH_LONG ).show();
			}
		} );
	}

	public static boolean createGLContext( int msaa )
	{
		if( sInstance == null ) return false;
		return sInstance.doCreateGLContext( msaa );
	}

	public static int getGLAttribute( int attr )
	{
		if( sInstance == null ) return 0;
		return sInstance.doGetGLAttribute( attr );
	}

	public static boolean deleteGLContext()
	{
		if( sInstance == null ) return false;
		return sInstance.doDeleteGLContext();
	}

	public static void engineThreadNotify()
	{
		// Сигнал от движка "готов новый кадр / состояние изменилось".
		// Рендер у нас идёт прямо в engine-потоке через eglSwapBuffers,
		// отдельного ожидания на Java-стороне не требуется.
	}

	public static void setTitle( final String title )
	{
		if( sInstance == null ) return;
		sInstance.runOnUiThread( new Runnable()
		{
			@Override
			public void run() { sInstance.setTitle( (CharSequence) title ); }
		} );
	}

	public static void setIcon( String path )
	{
		// иконка приложения задаётся манифестом, во время работы не меняется
	}

	public static String getAndroidID()
	{
		if( sInstance == null ) return "";
		try
		{
			return Settings.Secure.getString(
				sInstance.getContentResolver(), Settings.Secure.ANDROID_ID );
		}
		catch( Exception e ) { return ""; }
	}

	public static void saveID( String id )
	{
		if( sInstance == null ) return;
		sInstance.getSharedPreferences( "xash", Context.MODE_PRIVATE )
			.edit().putString( "engine_id", id ).apply();
	}

	public static String loadID()
	{
		if( sInstance == null ) return "";
		return sInstance.getSharedPreferences( "xash", Context.MODE_PRIVATE )
			.getString( "engine_id", "" );
	}

	public static void showMouse( int state )
	{
		// на телефоне/планшете аппаратного курсора обычно нет — заглушка
	}

	public static void shellExecute( String cmd )
	{
		Log.w( TAG, "shellExecute ignored: " + cmd );
	}

	// =====================================================================
	// Реализация EGL (EGL14, минимум API 17, у нас minSdk 21 — доступно)
	// =====================================================================
	private boolean doCreateGLContext( int msaa )
	{
		mEglLock.lock();
		try
		{
			mEglDisplay = EGL14.eglGetDisplay( EGL14.EGL_DEFAULT_DISPLAY );
			if( mEglDisplay == EGL14.EGL_NO_DISPLAY )
			{
				Log.e( TAG, "eglGetDisplay failed" );
				return false;
			}

			int[] version = new int[2];
			if( !EGL14.eglInitialize( mEglDisplay, version, 0, version, 1 ))
			{
				Log.e( TAG, "eglInitialize failed" );
				return false;
			}

			int[] attribs = {
				EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
				EGL14.EGL_RED_SIZE, 8,
				EGL14.EGL_GREEN_SIZE, 8,
				EGL14.EGL_BLUE_SIZE, 8,
				EGL14.EGL_ALPHA_SIZE, 8,
				EGL14.EGL_DEPTH_SIZE, 24,
				EGL14.EGL_STENCIL_SIZE, 8,
				EGL14.EGL_NONE
			};
			EGLConfig[] configs = new EGLConfig[1];
			int[] numConfigs = new int[1];
			if( !EGL14.eglChooseConfig( mEglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0 )
			    || numConfigs[0] <= 0 )
			{
				Log.e( TAG, "eglChooseConfig failed" );
				return false;
			}
			mEglConfig = configs[0];

			int[] ctxAttribs = { EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE };
			mEglContext = EGL14.eglCreateContext(
				mEglDisplay, mEglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0 );
			if( mEglContext == EGL14.EGL_NO_CONTEXT )
			{
				Log.e( TAG, "eglCreateContext failed" );
				return false;
			}

			Surface surface = mSurface.getHolder().getSurface();
			int[] surfAttribs = { EGL14.EGL_NONE };
			mEglSurface = EGL14.eglCreateWindowSurface(
				mEglDisplay, mEglConfig, surface, surfAttribs, 0 );
			if( mEglSurface == EGL14.EGL_NO_SURFACE )
			{
				Log.e( TAG, "eglCreateWindowSurface failed" );
				return false;
			}

			return EGL14.eglMakeCurrent( mEglDisplay, mEglSurface, mEglSurface, mEglContext );
		}
		finally { mEglLock.unlock(); }
	}

	private boolean doDeleteGLContext()
	{
		mEglLock.lock();
		try
		{
			if( mEglDisplay != EGL14.EGL_NO_DISPLAY )
			{
				EGL14.eglMakeCurrent( mEglDisplay, EGL14.EGL_NO_SURFACE,
					EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT );
				if( mEglSurface != EGL14.EGL_NO_SURFACE )
					EGL14.eglDestroySurface( mEglDisplay, mEglSurface );
				if( mEglContext != EGL14.EGL_NO_CONTEXT )
					EGL14.eglDestroyContext( mEglDisplay, mEglContext );
				EGL14.eglTerminate( mEglDisplay );
			}
			mEglDisplay = EGL14.EGL_NO_DISPLAY;
			mEglContext = EGL14.EGL_NO_CONTEXT;
			mEglSurface = EGL14.EGL_NO_SURFACE;
			return true;
		}
		finally { mEglLock.unlock(); }
	}

	private void doSwapBuffers()
	{
		if( mEglDisplay == EGL14.EGL_NO_DISPLAY || mEglSurface == EGL14.EGL_NO_SURFACE )
			return;
		EGL14.eglSwapBuffers( mEglDisplay, mEglSurface );
	}

	// state=false: временно отдать поверхность (сворачивание) без полного
	// уничтожения контекста; state=true: снова сделать текущим.
	private void doToggleEGL( boolean attach )
	{
		mEglLock.lock();
		try
		{
			if( mEglDisplay == EGL14.EGL_NO_DISPLAY ) return;
			if( attach )
				EGL14.eglMakeCurrent( mEglDisplay, mEglSurface, mEglSurface, mEglContext );
			else
				EGL14.eglMakeCurrent( mEglDisplay, EGL14.EGL_NO_SURFACE,
					EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT );
		}
		finally { mEglLock.unlock(); }
	}

	// Best-effort: движок запрашивает биты конкретных каналов конфига.
	// Некритично для работы (используется для логов/адаптации), поэтому
	// при неизвестном attr возвращаем 0, а не падаем.
	private int doGetGLAttribute( int attr )
	{
		if( mEglDisplay == EGL14.EGL_NO_DISPLAY || mEglConfig == null ) return 0;
		int[] value = new int[1];
		int eglAttr;
		switch( attr )
		{
			case 0: eglAttr = EGL14.EGL_RED_SIZE; break;
			case 1: eglAttr = EGL14.EGL_GREEN_SIZE; break;
			case 2: eglAttr = EGL14.EGL_BLUE_SIZE; break;
			case 3: eglAttr = EGL14.EGL_ALPHA_SIZE; break;
			case 4: eglAttr = EGL14.EGL_DEPTH_SIZE; break;
			case 5: eglAttr = EGL14.EGL_STENCIL_SIZE; break;
			default: return 0;
		}
		if( EGL14.eglGetConfigAttrib( mEglDisplay, mEglConfig, eglAttr, value, 0 ))
			return value[0];
		return 0;
	}

	// =====================================================================
	// Ввод с клавиатуры (Activity перехватывает системные key-события)
	// =====================================================================
	@Override
	public boolean dispatchKeyEvent( KeyEvent event )
	{
		int action = event.getAction();
		if( action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP )
		{
			nativeKey( action == KeyEvent.ACTION_DOWN ? 1 : 0, event.getKeyCode() );
			return true;
		}
		return super.dispatchKeyEvent( event );
	}
}
