/* Verification policy for the 64 MiB rosemary/maltose TerraOS 1.5 release.
 * All signature processing and digest operations use pinned AOSP libavb.
 * New product builds, signers and rollback levels require an explicit review. */
#include "trust.h"
#include "avb_footer.h"
#include "avb_vbmeta_image.h"
#include "avb_hash_descriptor.h"
#include "avb_property_descriptor.h"
#include "avb_sha.h"
#include "avb_util.h"
#include "public.h"
#include <string.h>

enum {
    PART_SIZE = 64 * 1024 * 1024, PAGE = 2048, ALIGNMENT = 4096,
    AUTH = 320, AUX = 960, META = AVB_VBMETA_IMAGE_HEADER_SIZE + AUTH + AUX,
    DESCS = 424, KEY_END = DESCS + sizeof(public_key),
    DIGEST = AVB_SHA256_DIGEST_SIZE, SIGNATURE = 256
};
_Static_assert(sizeof(public_key) == 520 && sizeof(salt) == DIGEST, "wrong release key or salt");
_Static_assert(META == 1536 && KEY_END == 944, "wrong release metadata");

static int zeroed(const uint8_t *p, size_t n) {
    return n == 0 || (!p[0] && memcmp(p,p+1,n-1) == 0);
}

/* Exact signed release metadata. libavb additionally validates the wire format.
 * The extra layout checks keep untrusted offsets out of the accepted profile. */
static bool metadata(const uint8_t *vb) {
    static const char release[AVB_RELEASE_STRING_SIZE] = "avbtool 1.4.0";
    AvbVBMetaImageHeader h;
    avb_vbmeta_image_header_to_host_byte_order((const AvbVBMetaImageHeader *)vb,&h);
    if (memcmp(h.magic,AVB_MAGIC,AVB_MAGIC_LEN) ||
        h.required_libavb_version_major != 1 || h.required_libavb_version_minor ||
        h.algorithm_type != AVB_ALGORITHM_TYPE_SHA256_RSA2048 ||
        h.rollback_index != 1 || h.rollback_index_location || h.flags ||
        h.authentication_data_block_size != AUTH || h.auxiliary_data_block_size != AUX ||
        h.hash_offset || h.hash_size != DIGEST ||
        h.signature_offset != DIGEST || h.signature_size != SIGNATURE ||
        h.descriptors_offset || h.descriptors_size != DESCS ||
        h.public_key_offset != DESCS || h.public_key_size != sizeof(public_key) ||
        h.public_key_metadata_size || h.public_key_metadata_offset != KEY_END ||
        memcmp(h.release_string,release,sizeof(release)) || !zeroed(h.reserved,sizeof(h.reserved)))
        return false;
    const uint8_t *auth = vb + AVB_VBMETA_IMAGE_HEADER_SIZE;
    const uint8_t *aux = auth + AUTH;
    if (!zeroed(auth+DIGEST+SIGNATURE,AUTH-DIGEST-SIGNATURE) ||
        !zeroed(aux+KEY_END,AUX-KEY_END) || memcmp(aux+DESCS,public_key,sizeof(public_key)))
        return false;
    const uint8_t *signer = NULL;
    size_t signer_len = 0;
    return avb_vbmeta_image_verify(vb,META,&signer,&signer_len) == AVB_VBMETA_VERIFY_RESULT_OK &&
           signer && signer_len == sizeof(public_key) && !memcmp(signer,public_key,signer_len);
}

struct Policy {
    unsigned index;
    uint64_t raw;
    const uint8_t *expected_digest;
};

static bool descriptor(const AvbDescriptor *src, void *opaque) {
    struct Policy *policy = opaque;
    AvbDescriptor d;
    if (!avb_descriptor_validate_and_byteswap(src,&d) || d.num_bytes_following > DESCS)
        return false;
    const uint8_t *bytes = (const uint8_t *)src;
    const size_t total = sizeof(d) + (size_t)d.num_bytes_following;
    if (policy->index == 0) {
        static const char algorithm[32] = "sha256";
        AvbHashDescriptor hash;
        if (d.tag != AVB_DESCRIPTOR_TAG_HASH || total != sizeof(hash)+4+sizeof(salt)+DIGEST ||
            !avb_hash_descriptor_validate_and_byteswap((const AvbHashDescriptor *)src,&hash) ||
            hash.flags || hash.image_size != policy->raw || hash.partition_name_len != 4 ||
            hash.salt_len != sizeof(salt) || hash.digest_len != DIGEST ||
            memcmp(hash.hash_algorithm,algorithm,sizeof(algorithm)) ||
            !zeroed(hash.reserved,sizeof(hash.reserved))) return false;
        const uint8_t *name = bytes+sizeof(hash);
        if (memcmp(name,"boot",4) || memcmp(name+4,salt,sizeof(salt))) return false;
        policy->expected_digest = name+4+sizeof(salt);
    } else {
        static const char *const keys[] = {
            "com.android.build.boot.os_version", "com.android.build.boot.fingerprint"
        };
        static const char *const values[] = {
            "17", "Redmi/lineage_rosemary/rosemary:17/CP2A.260605.016/a45ec9e004:userdebug/release-keys"
        };
        AvbPropertyDescriptor p;
        if (policy->index > 2 || d.tag != AVB_DESCRIPTOR_TAG_PROPERTY || total < sizeof(p) ||
            !avb_property_descriptor_validate_and_byteswap((const AvbPropertyDescriptor *)src,&p))
            return false;
        const char *key = keys[policy->index-1], *value = values[policy->index-1];
        const size_t k = strlen(key), v = strlen(value), used = sizeof(p)+k+v+2;
        if (total != ((used+7)&~(size_t)7) || p.key_num_bytes != k || p.value_num_bytes != v ||
            memcmp(bytes+sizeof(p),key,k+1) || memcmp(bytes+sizeof(p)+k+1,value,v+1) ||
            !zeroed(bytes+used,total-used)) return false;
    }
    policy->index++;
    return true;
}

int terra_trusted_boot(const unsigned char *image, size_t len) {
    if (!image || len != PART_SIZE || memcmp(image,"ANDROID!",8)) return 0;
    AvbFooter f;
    const size_t end = len - AVB_FOOTER_SIZE;
    if (!avb_footer_validate_and_byteswap((const AvbFooter *)(image+end),&f) ||
        f.version_major != 1 || f.version_minor || !zeroed(f.reserved,sizeof(f.reserved)) ||
        f.original_image_size < PAGE || f.original_image_size > end-META ||
        f.original_image_size%PAGE || f.vbmeta_size != META || f.vbmeta_offset > end-META ||
        f.vbmeta_offset != ((f.original_image_size+ALIGNMENT-1)/ALIGNMENT)*ALIGNMENT)
        return 0;
    /* libavb expects aligned metadata even if the caller supplied an unaligned buffer. */
    _Alignas(8) uint8_t vb[META];
    memcpy(vb,image+f.vbmeta_offset,META);
    struct Policy policy = {.raw=f.original_image_size};
    if (!metadata(vb) || !avb_descriptor_foreach(vb,META,descriptor,&policy) ||
        policy.index != 3 || !policy.expected_digest ||
        !zeroed(image+policy.raw,f.vbmeta_offset-policy.raw) ||
        !zeroed(image+f.vbmeta_offset+META,end-f.vbmeta_offset-META))
        return 0;
    AvbSHA256Ctx ctx;
    avb_sha256_init(&ctx);
    avb_sha256_update(&ctx,salt,sizeof(salt));
    avb_sha256_update(&ctx,image,(size_t)policy.raw);
    const uint8_t *digest = avb_sha256_final(&ctx);
    return digest && avb_safe_memcmp(digest,policy.expected_digest,DIGEST) == 0;
}
