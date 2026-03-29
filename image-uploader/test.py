import boto3

s3 = boto3.client('s3', endpoint_url='http://localhost:4566', config=boto3.session.Config(signature_version='s3v4'))
print('Creating bucket...')
s3.create_bucket(Bucket='image-upload-bucket')
print('Bucket created!')
