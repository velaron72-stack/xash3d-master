package in.celest.xash3d;

import android.content.Context;
import android.view.MotionEvent;
import android.view.SurfaceView;

/**
 * Поверхность, в которую движок рисует через EGL (см. XashActivity.doCreateGLContext).
 * Также единственная точка приёма touch-ввода — форвардит его напрямую
 * в native-функции движка.
 */
public class EngineSurface extends SurfaceView
{
	public EngineSurface( Context context )
	{
		super( context );
		setFocusable( true );
		setFocusableInTouchMode( true );
		requestFocus();
	}

	@Override
	public boolean onTouchEvent( MotionEvent event )
	{
		final int action = event.getActionMasked();
		final int pointerIndex = event.getActionIndex();
		final int pointerId = event.getPointerId( pointerIndex );

		int nativeAction;
		switch( action )
		{
			case MotionEvent.ACTION_DOWN:
			case MotionEvent.ACTION_POINTER_DOWN:
				nativeAction = 0; // down
				break;
			case MotionEvent.ACTION_UP:
			case MotionEvent.ACTION_POINTER_UP:
			case MotionEvent.ACTION_CANCEL:
				nativeAction = 1; // up
				break;
			case MotionEvent.ACTION_MOVE:
				nativeAction = 2; // move
				break;
			default:
				return false;
		}

		if( action == MotionEvent.ACTION_MOVE )
		{
			// на ACTION_MOVE может быть сразу несколько накопленных точек
			int count = event.getPointerCount();
			for( int i = 0; i < count; i++ )
			{
				XashActivity.nativeTouch(
					event.getPointerId( i ), nativeAction,
					event.getX( i ) / getWidth(), event.getY( i ) / getHeight() );
			}
		}
		else
		{
			XashActivity.nativeTouch(
				pointerId, nativeAction,
				event.getX( pointerIndex ) / getWidth(),
				event.getY( pointerIndex ) / getHeight() );
		}
		return true;
	}

	@Override
	public boolean onGenericMotionEvent( MotionEvent event )
	{
		// внешняя мышь (USB-OTG / Bluetooth)
		if(( event.getSource() & android.view.InputDevice.SOURCE_MOUSE ) != 0
		   && event.getAction() == MotionEvent.ACTION_HOVER_MOVE )
		{
			XashActivity.nativeMouseMove( event.getX(), event.getY() );
			return true;
		}
		return super.onGenericMotionEvent( event );
	}
}
