/* bananaufs: READ-ONLY UFS descriptor reader for BananaHealth. MIT licence.
 *
 * Sends one kind of command, the JEDEC UFS "standard read" query (function 0x01)
 * with opcode READ DESCRIPTOR (0x01), and only for the three descriptors listed in
 * _start(). It takes no opcode or address from the caller. It never requests string
 * descriptors, so it cannot return the serial number.
 *
 * Freestanding (no libc) so that the binary is small and easy to reproduce. */
#include <linux/bsg.h>
#include <linux/fcntl.h>
#include <linux/types.h>
#include <asm/unistd.h>
#include "scsi_bsg_ufs.h"

#define SG_IO 0x2285
#define EXPORT __attribute__((used, noreturn))

static unsigned char page[4096] __attribute__((aligned(4096)));
static struct ufs_bsg_request req;
static struct ufs_bsg_reply rsp;
static struct sg_io_v4 io;

static long sys(long nr, long a, long b, long c, long d)
{
	register long x8 __asm__("x8") = nr;
	register long x0 __asm__("x0") = a;
	register long x1 __asm__("x1") = b;
	register long x2 __asm__("x2") = c;
	register long x3 __asm__("x3") = d;

	__asm__ volatile("svc 0" : "+r"(x0) : "r"(x8), "r"(x1), "r"(x2), "r"(x3) : "memory", "cc");
	return x0;
}

/* Keep the compiler from turning these loops into libc calls. */
static void zero(volatile unsigned char *p, unsigned long n)
{
	while (n--)
		*p++ = 0;
}

static void out(const char *s, unsigned long n)
{
	while (n) {
		long w = sys(__NR_write, 1, (long)s, (long)n, 0);

		if (w <= 0)
			return;
		s += w;
		n -= (unsigned long)w;
	}
}

static void puts_(const char *s)
{
	unsigned long n = 0;

	while (s[n])
		n++;
	out(s, n);
}

static void read_descriptor(int fd, const char *key, int idn)
{
	static const char digits[] = "0123456789abcdef";
	static char hex[512];
	unsigned int len, i;

	zero(page, sizeof(page));
	zero((void *)&req, sizeof(req));
	zero((void *)&rsp, sizeof(rsp));
	zero((void *)&io, sizeof(io));
	req.msgcode = 0x16; /* UPIU_TRANSACTION_QUERY_REQ */
	req.upiu_req.header.dword_0 = __builtin_bswap32(0x16000000);
	req.upiu_req.header.dword_1 = __builtin_bswap32(0x00010000); /* standard read */
	req.upiu_req.qr.opcode = 1; /* READ DESCRIPTOR */
	req.upiu_req.qr.idn = (__u8)idn;
	req.upiu_req.qr.length = __builtin_bswap16(255);
	io.guard = 'Q';
	io.protocol = BSG_PROTOCOL_SCSI;
	io.subprotocol = BSG_SUB_PROTOCOL_SCSI_TRANSPORT;
	io.request = (__u64)&req;
	io.request_len = sizeof(req);
	io.response = (__u64)&rsp;
	io.max_response_len = sizeof(rsp);
	/* ufs_bsg.c returns descriptor data through the request payload. */
	io.dout_xferp = (__u64)page;
	io.dout_xfer_len = sizeof(page);

	puts_(key);
	if (sys(__NR_ioctl, fd, SG_IO, (long)&io, 0) < 0 || rsp.result) {
		puts_("\tE\t\n");
		return;
	}
	if ((__builtin_bswap32(rsp.upiu_rsp.header.dword_1) >> 8) & 0xff) {
		puts_("\tN\t\n"); /* the chip rejected the query */
		return;
	}
	len = page[0];
	for (i = 0; i < len; i++) {
		hex[2 * i] = digits[page[i] >> 4];
		hex[2 * i + 1] = digits[page[i] & 15];
	}
	puts_("\tV\t");
	out(hex, 2 * len);
	puts_("\n");
}

static EXPORT void run(long *sp)
{
	/* The node needs O_RDWR to accept a query; no write query exists in this file. */
	long fd = sp[0] == 2 ? sys(__NR_openat, AT_FDCWD, sp[2], O_RDWR | O_CLOEXEC, 0) : -1;

	if (fd < 0) {
		puts_("desc.health\tE\t\n");
		sys(__NR_exit, 1, 0, 0, 0);
	}
	read_descriptor((int)fd, "desc.device", 0x00);
	read_descriptor((int)fd, "desc.geometry", 0x07);
	read_descriptor((int)fd, "desc.health", 0x09);
	sys(__NR_exit, 0, 0, 0, 0);
	__builtin_unreachable();
}

__asm__(".globl _start\n_start:\n\tmov x0, sp\n\tb run\n");
