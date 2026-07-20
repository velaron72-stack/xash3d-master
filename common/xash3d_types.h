// basic typedefs
#ifndef XASH_TYPES_H
#define XASH_TYPES_H
typedef unsigned char byte;
typedef int		sound_t;
typedef float		vec_t;
typedef vec_t		vec2_t[2];
typedef vec_t		vec3_t[3];
typedef vec_t		vec4_t[4];
typedef vec_t		quat_t[4];
typedef byte		rgba_t[4];	// unsigned byte colorpack
typedef byte		rgb_t[3];		// unsigned byte colorpack
typedef vec_t		matrix3x4[3][4];
typedef vec_t		matrix4x4[4][4];

#undef true
#undef false

#ifndef __cplusplus
typedef enum { false, true }	qboolean;
#else
typedef int qboolean;
#endif


// --- [FWGS net port: iteration 1] portability macros required by IPv6 netadr.h / net_ws.* ---
#if !defined( XASH_LITTLE_ENDIAN ) && !defined( XASH_BIG_ENDIAN )
#if defined(__i386__) || defined(_M_X86) || defined(__x86_64__) || defined(_M_X64) || \
    defined(__ARMEL__) || defined(__AARCH64EL__) || defined(_MIPSEL) || defined(__MIPSEL) || defined(__MIPSEL__) || \
    ( defined(__BYTE_ORDER__) && __BYTE_ORDER__ == __ORDER_LITTLE_ENDIAN__ )
#define XASH_LITTLE_ENDIAN 1
#endif
#endif

#ifndef RETURNS_NONNULL
#if defined(__GNUC__) && (__GNUC__ >= 5)
#define RETURNS_NONNULL __attribute__(( returns_nonnull ))
#else
#define RETURNS_NONNULL
#endif
#endif

#ifndef STATIC_CHECK_SIZEOF
// both 32- and 64-bit sizes are equal for the packed netadr_t (20 bytes)
#define STATIC_CHECK_SIZEOF( type, size32, size64 ) \
	extern char xash_static_check_sizeof_##type[ ( sizeof( type ) == (size32) ) ? 1 : -1 ]
#endif
// --- [end FWGS net port: iteration 1] ---

#endif // XASH_TYPES_H
